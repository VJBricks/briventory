package database;

import ch.varani.vorm.PersistenceContext;
import ch.varani.vorm.testkit.InheritanceGroupContract;
import jupiter.J5WithApplication;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

import static jooq.Tables.ACCOUNT;
import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_TYPE;
import static jooq.Tables.LOCKER;
import static jooq.Tables.LOCKER_SIZE;
import static jooq.Tables.PRIVATE_CONTAINER;
import static jooq.Tables.SHARED_CONTAINER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Integration tests of the inheritance group {@code {private_container, shared_container}} of {@code container}: a
 * <em>partition</em>, enforced by the deferred constraint triggers {@code trg_inheritance_group_container_kind}
 * (database 0.2.0, function {@code trgfunc_check_inheritance_group}). Every container is exactly one of private or
 * shared, checked at the commit of the transaction, whatever the order of the writes within it. Besides its own tests,
 * it runs the inheritance test contract of vORM ({@link InheritanceGroupContract}) on the group.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database}. The rows are written through {@link BriventoryDB}, in transactions
 * (Invariant 2). Each test writes the containers of an account, a container type and a locker size of its own, named
 * after a UUID, and deletes them all afterwards. Since database 0.3.0, every container holds the lockers its type
 * requires ({@code trg_container_lockers}): each container of the tests is written with one locker.</p>
 */
@DisplayName("Inheritance group of the containers (partition)")
class ContainerKindGroupTest extends J5WithApplication implements InheritanceGroupContract {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The SQLSTATE of a {@code check_violation}, raised by the triggers when the partition is broken. */
  private static final String CHECK_VIOLATION = "23514";
  /** The minimum number of lockers of the container type of the tests. */
  private static final short MIN_LOCKERS = 1;
  /** The maximum number of lockers of the container type of the tests. */
  private static final short MAX_LOCKERS = 10;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The identifier of the account of the current test, owner of its private containers. */
  private long idAccount;
  /** The identifier of the container type of the current test, given to all its containers. */
  private long idContainerType;
  /** The identifier of the locker size of the current test, given to the locker of each of its containers. */
  private long idLockerSize;

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Creates the account, the container type and the locker size of the current test, named after a UUID. */
  @BeforeEach
  void setUp() {
    briventoryDB = instanceOf(BriventoryDB.class);
    final String unique = UUID.randomUUID().toString();
    idAccount = briventoryDB.produceInTransaction(
        dslContext -> dslContext.insertInto(ACCOUNT, ACCOUNT.FIRSTNAME, ACCOUNT.LASTNAME, ACCOUNT.EMAIL,
                                            ACCOUNT.PASSWORD)
                                .values(unique, unique, unique + "@example.org", unique)
                                .returning(ACCOUNT.ID)
                                .fetchSingle()
                                .getId());
    idContainerType = briventoryDB.produceInTransaction(
        dslContext -> dslContext.insertInto(CONTAINER_TYPE, CONTAINER_TYPE.NAME, CONTAINER_TYPE.MIN_LOCKERS,
                                            CONTAINER_TYPE.MAX_LOCKERS)
                                .values(unique, MIN_LOCKERS, MAX_LOCKERS)
                                .returning(CONTAINER_TYPE.ID)
                                .fetchSingle()
                                .getId());
    // Unique dimensions: the sizes of the tests running concurrently never collide.
    final double length = ThreadLocalRandom.current().nextDouble();
    idLockerSize = briventoryDB.produceInTransaction(
        dslContext -> dslContext.insertInto(LOCKER_SIZE, LOCKER_SIZE.NAME, LOCKER_SIZE.LENGTH, LOCKER_SIZE.WIDTH,
                                            LOCKER_SIZE.HEIGHT)
                                .values(unique, length, length, length)
                                .returning(LOCKER_SIZE.ID)
                                .fetchSingle()
                                .getId());
  }

  /**
   * Deletes the lockers and the containers of the current test (their children with them, by cascade), its type, its
   * locker size and its account.
   */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(LOCKER).where(LOCKER.ID_LOCKER_SIZE.eq(idLockerSize)).execute();
      dslContext.deleteFrom(CONTAINER).where(CONTAINER.ID_CONTAINER_TYPE.eq(idContainerType)).execute();
      dslContext.deleteFrom(LOCKER_SIZE).where(LOCKER_SIZE.ID.eq(idLockerSize)).execute();
      dslContext.deleteFrom(CONTAINER_TYPE).where(CONTAINER_TYPE.ID.eq(idContainerType)).execute();
      dslContext.deleteFrom(ACCOUNT).where(ACCOUNT.ID.eq(idAccount)).execute();
    });
  }

  // *******************************************************************************************************************
  // InheritanceGroupContract Implementation
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public PersistenceContext persistenceContext() {
    return briventoryDB;
  }

  /** {@inheritDoc} */
  @Override
  public Table<?> parent() {
    return CONTAINER;
  }

  /** {@inheritDoc} */
  @Override
  public String trigger() {
    return "trg_inheritance_group_container_kind";
  }

  /** {@inheritDoc} A container of the type of the current test, with the locker its type requires. */
  @Override
  public Object insertParent(final DSLContext dslContext) {
    return insertContainer(dslContext);
  }

  /** {@inheritDoc} A private container is owned by the account of the current test. */
  @Override
  public void insertChild(final DSLContext dslContext, final Table<?> child, final Object key) {
    if (child.equals(PRIVATE_CONTAINER)) {
      insertPrivate(dslContext, (Long) key);
    } else {
      InheritanceGroupContract.super.insertChild(dslContext, child, key);
    }
  }

  /** {@inheritDoc} The lockers of the container first. */
  @Override
  public void deleteParent(final DSLContext dslContext, final Object key) {
    deleteContainer(dslContext, (Long) key);
  }

  // *******************************************************************************************************************
  // Helpers
  // *******************************************************************************************************************

  /**
   * Inserts a container of the type of the current test, with one locker and without child.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   *
   * @return the identifier of the new container.
   */
  private long insertContainer(final DSLContext dslContext) {
    final long idContainer = dslContext.insertInto(CONTAINER, CONTAINER.ID_CONTAINER_TYPE)
                                       .values(idContainerType)
                                       .returning(CONTAINER.ID)
                                       .fetchSingle()
                                       .getId();
    dslContext.insertInto(LOCKER, LOCKER.ID_CONTAINER, LOCKER.ID_LOCKER_SIZE, LOCKER.POSITION)
              .values(idContainer, idLockerSize, (short) 0)
              .execute();
    return idContainer;
  }

  /**
   * Deletes a container, after its lockers.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idContainer the identifier of the container.
   */
  private static void deleteContainer(final DSLContext dslContext, final long idContainer) {
    dslContext.deleteFrom(LOCKER).where(LOCKER.ID_CONTAINER.eq(idContainer)).execute();
    dslContext.deleteFrom(CONTAINER).where(CONTAINER.ID.eq(idContainer)).execute();
  }

  /**
   * Makes a container private, owned by the account of the current test.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idContainer the identifier of the container.
   */
  private void insertPrivate(final DSLContext dslContext, final long idContainer) {
    dslContext.insertInto(PRIVATE_CONTAINER, PRIVATE_CONTAINER.ID_CONTAINER, PRIVATE_CONTAINER.ID_ACCOUNT)
              .values(idContainer, idAccount)
              .execute();
  }

  /**
   * Makes a container shared.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idContainer the identifier of the container.
   */
  private void insertShared(final DSLContext dslContext, final long idContainer) {
    dslContext.insertInto(SHARED_CONTAINER, SHARED_CONTAINER.ID_CONTAINER).values(idContainer).execute();
  }

  /**
   * Commits a private container, written in its own transaction.
   *
   * @return the identifier of the container.
   */
  private long commitPrivateContainer() {
    return briventoryDB.produceInTransaction(dslContext -> {
      final long idContainer = insertContainer(dslContext);
      insertPrivate(dslContext, idContainer);
      return idContainer;
    });
  }

  /**
   * Describes the kind of a container, as the database holds it.
   *
   * @param idContainer the identifier of the container.
   *
   * @return {@code "private"}, {@code "shared"}, {@code "both"}, {@code "none"} for a container without child, or
   * {@code "absent"} for a container that does not exist.
   */
  private String kindOf(final long idContainer) {
    return briventoryDB.produceInConnection(dslContext -> {
      if (!dslContext.fetchExists(CONTAINER, CONTAINER.ID.eq(idContainer))) {
        return "absent";
      }
      final boolean isPrivate =
          dslContext.fetchExists(PRIVATE_CONTAINER, PRIVATE_CONTAINER.ID_CONTAINER.eq(idContainer));
      final boolean isShared =
          dslContext.fetchExists(SHARED_CONTAINER, SHARED_CONTAINER.ID_CONTAINER.eq(idContainer));
      if (isPrivate && isShared) {
        return "both";
      }
      if (isPrivate) {
        return "private";
      }
      return isShared ? "shared" : "none";
    });
  }

  /**
   * Runs a transaction that breaks the partition, and checks that its commit is refused with a {@code check_violation}
   * raised by the trigger {@code trg_inheritance_group_container_kind}.
   *
   * @param transaction the writes of the transaction.
   */
  private void assertRefused(final Consumer<DSLContext> transaction) {
    // Play rethrows the SQLException of the commit as is (a checked exception, thrown without being declared).
    final Exception exception = assertThrows(Exception.class, () -> briventoryDB.consumeInTransaction(transaction));
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof final SQLException sqlException) {
        assertEquals(CHECK_VIOLATION, sqlException.getSQLState(), "a check_violation");
        assertTrue(sqlException.getMessage().contains("trg_inheritance_group_container_kind"), "raised by the trigger");
        return;
      }
    }
    fail("no SQLException in the causes of " + exception);
  }

  // *******************************************************************************************************************
  // Valid transactions
  // *******************************************************************************************************************

  /** A container and its private child, written in one transaction, are committed. */
  @Test
  void privateContainerCommits() {
    assertEquals("private", kindOf(commitPrivateContainer()));
  }

  /** A container and its shared child, written in one transaction, are committed. */
  @Test
  void sharedContainerCommits() {
    final long idContainer = briventoryDB.produceInTransaction(dslContext -> {
      final long id = insertContainer(dslContext);
      insertShared(dslContext, id);
      return id;
    });
    assertEquals("shared", kindOf(idContainer));
  }

  /** A private container made shared in one transaction (child deleted, the other inserted) is committed. */
  @Test
  void changeOfKindCommits() {
    final long idContainer = commitPrivateContainer();
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(PRIVATE_CONTAINER).where(PRIVATE_CONTAINER.ID_CONTAINER.eq(idContainer)).execute();
      insertShared(dslContext, idContainer);
    });
    assertEquals("shared", kindOf(idContainer));
  }

  /** The deletion of a container deletes its child by cascade, and is committed: the parent is gone. */
  @Test
  void containerDeletionCommits() {
    final long idContainer = commitPrivateContainer();
    briventoryDB.consumeInTransaction(dslContext -> deleteContainer(dslContext, idContainer));
    assertEquals("absent", kindOf(idContainer));
  }

  /** A container inserted then deleted in the same transaction, without ever having a child, is committed. */
  @Test
  void containerInsertedAndDeletedCommits() {
    final long idContainer = briventoryDB.produceInTransaction(dslContext -> {
      final long id = insertContainer(dslContext);
      deleteContainer(dslContext, id);
      return id;
    });
    assertEquals("absent", kindOf(idContainer));
  }

  // *******************************************************************************************************************
  // Refused transactions
  // *******************************************************************************************************************

  /** A container committed without child is refused, and nothing of the transaction remains. */
  @Test
  void containerWithoutChildRefused() {
    final long[] idContainer = new long[1];
    assertRefused(dslContext -> idContainer[0] = insertContainer(dslContext));
    assertEquals("absent", kindOf(idContainer[0]));
  }

  /** A container committed both private and shared is refused, and nothing of the transaction remains. */
  @Test
  void containerWithTwoChildrenRefused() {
    final long[] idContainer = new long[1];
    assertRefused(dslContext -> {
      idContainer[0] = insertContainer(dslContext);
      insertPrivate(dslContext, idContainer[0]);
      insertShared(dslContext, idContainer[0]);
    });
    assertEquals("absent", kindOf(idContainer[0]));
  }

  /** A shared child added to a committed private container is refused; the container stays private. */
  @Test
  void secondChildRefused() {
    final long idContainer = commitPrivateContainer();
    assertRefused(dslContext -> insertShared(dslContext, idContainer));
    assertEquals("private", kindOf(idContainer));
  }

  /** The deletion of the only child of a committed container is refused; the container stays private. */
  @Test
  void lastChildDeletionRefused() {
    final long idContainer = commitPrivateContainer();
    assertRefused(dslContext -> dslContext.deleteFrom(PRIVATE_CONTAINER)
                                          .where(PRIVATE_CONTAINER.ID_CONTAINER.eq(idContainer))
                                          .execute());
    assertEquals("private", kindOf(idContainer));
  }

}
