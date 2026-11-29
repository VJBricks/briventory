package database;

import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_TYPE;
import static jooq.Tables.LOCKER;
import static jooq.Tables.LOCKER_SIZE;
import static jooq.Tables.SHARED_CONTAINER;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests of the number of lockers of a container, enforced by the deferred constraint triggers
 * {@code trg_container_lockers} (database 0.3.0, function {@code trgfunc_check_container_lockers}): a container holds
 * between the {@code min_lockers} and the {@code max_lockers} of its type, checked at the commit, when the container is
 * created or changes type, when a locker is added, moved or removed, and when the bounds of a type change. The tests
 * also cover the deferred uniqueness of the position of a locker in its container.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database}. The rows are written through {@link BriventoryDB}, in transactions (Invariant 2).
 * Each test writes two container types (1 to 2 lockers, 2 to 3 lockers) and a locker size of its own, named after a
 * UUID, and deletes them, with its containers and their lockers, afterwards.</p>
 */
@DisplayName("Number of lockers of a container")
class ContainerLockersTriggerTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The trigger that checks the number of lockers. */
  private static final String TRIGGER = "trg_container_lockers";
  /** The constraint that keeps the positions of the lockers of a container unique. */
  private static final String UNIQUE_POSITION = "unique_locker_on_container_and_position";
  /** The minimum number of lockers of the small type. */
  private static final short SMALL_MIN = 1;
  /** The maximum number of lockers of the small type. */
  private static final short SMALL_MAX = 2;
  /** The minimum number of lockers of the large type. */
  private static final short LARGE_MIN = 2;
  /** The maximum number of lockers of the large type. */
  private static final short LARGE_MAX = 3;
  /** The first position of a container. */
  private static final short FIRST = 0;
  /** The second position of a container. */
  private static final short SECOND = 1;
  /** The third position of a container. */
  private static final short THIRD = 2;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The identifier of the type of 1 to 2 lockers of the current test. */
  private long idSmallType;
  /** The identifier of the type of 2 to 3 lockers of the current test. */
  private long idLargeType;
  /** The identifier of the locker size of the current test. */
  private long idLockerSize;

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Creates the two container types and the locker size of the current test. */
  @BeforeEach
  void setUp() {
    briventoryDB = instanceOf(BriventoryDB.class);
    final String unique = UUID.randomUUID().toString();
    idSmallType = insertType(unique + " small", SMALL_MIN, SMALL_MAX);
    idLargeType = insertType(unique + " large", LARGE_MIN, LARGE_MAX);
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

  /** Deletes the lockers and the containers of the current test, then its types and its locker size. */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(LOCKER).where(LOCKER.ID_LOCKER_SIZE.eq(idLockerSize)).execute();
      dslContext.deleteFrom(CONTAINER).where(CONTAINER.ID_CONTAINER_TYPE.in(idSmallType, idLargeType)).execute();
      dslContext.deleteFrom(CONTAINER_TYPE).where(CONTAINER_TYPE.ID.in(idSmallType, idLargeType)).execute();
      dslContext.deleteFrom(LOCKER_SIZE).where(LOCKER_SIZE.ID.eq(idLockerSize)).execute();
    });
  }

  // *******************************************************************************************************************
  // Helpers
  // *******************************************************************************************************************

  /**
   * Inserts a container type.
   *
   * @param name the name of the type.
   * @param minLockers the minimum number of lockers.
   * @param maxLockers the maximum number of lockers.
   *
   * @return the identifier of the type.
   */
  private long insertType(final String name, final short minLockers, final short maxLockers) {
    return briventoryDB.produceInTransaction(
        dslContext -> dslContext.insertInto(CONTAINER_TYPE, CONTAINER_TYPE.NAME, CONTAINER_TYPE.MIN_LOCKERS,
                                            CONTAINER_TYPE.MAX_LOCKERS)
                                .values(name, minLockers, maxLockers)
                                .returning(CONTAINER_TYPE.ID)
                                .fetchSingle()
                                .getId());
  }

  /**
   * Inserts a shared container of the given type, without locker.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idType the identifier of the type.
   *
   * @return the identifier of the container.
   */
  private static long insertContainer(final DSLContext dslContext, final long idType) {
    final long idContainer = dslContext.insertInto(CONTAINER, CONTAINER.ID_CONTAINER_TYPE)
                                       .values(idType)
                                       .returning(CONTAINER.ID)
                                       .fetchSingle()
                                       .getId();
    dslContext.insertInto(SHARED_CONTAINER, SHARED_CONTAINER.ID_CONTAINER).values(idContainer).execute();
    return idContainer;
  }

  /**
   * Inserts lockers in a container, at the given positions.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idContainer the identifier of the container.
   * @param positions the positions of the lockers.
   */
  private void insertLockers(final DSLContext dslContext, final long idContainer, final short... positions) {
    for (final short position : positions) {
      dslContext.insertInto(LOCKER, LOCKER.ID_CONTAINER, LOCKER.ID_LOCKER_SIZE, LOCKER.POSITION)
                .values(idContainer, idLockerSize, position)
                .execute();
    }
  }

  /**
   * Commits a shared container of the given type, with lockers at the given positions.
   *
   * @param idType the identifier of the type.
   * @param positions the positions of the lockers.
   *
   * @return the identifier of the container.
   */
  private long commitContainer(final long idType, final short... positions) {
    return briventoryDB.produceInTransaction(dslContext -> {
      final long idContainer = insertContainer(dslContext, idType);
      insertLockers(dslContext, idContainer, positions);
      return idContainer;
    });
  }

  /**
   * Counts the lockers of a container.
   *
   * @param idContainer the identifier of the container.
   *
   * @return the number of its lockers.
   */
  private int lockersOf(final long idContainer) {
    return briventoryDB.produceInConnection(dslContext -> dslContext.fetchCount(LOCKER,
                                                                                LOCKER.ID_CONTAINER.eq(idContainer)));
  }

  /**
   * Asserts that a transaction is refused by the trigger {@value #TRIGGER}.
   *
   * @param transaction the transaction.
   */
  private static void assertRefused(final Executable transaction) {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, TRIGGER, transaction);
  }

  // *******************************************************************************************************************
  // Valid transactions
  // *******************************************************************************************************************

  /** A container committed with as many lockers as its type allows, at most and at least, is accepted. */
  @Test
  void containerWithinBoundsCommits() {
    assertEquals(SMALL_MIN, lockersOf(commitContainer(idSmallType, FIRST)));
    assertEquals(SMALL_MAX, lockersOf(commitContainer(idSmallType, FIRST, SECOND)));
  }

  /** Two lockers swapping their positions in one transaction are accepted: the uniqueness is checked at the commit. */
  @Test
  void swappingPositionsCommits() {
    final long idContainer = commitContainer(idSmallType, FIRST, SECOND);
    briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(LOCKER)
                                .set(LOCKER.POSITION, LOCKER.POSITION.neg().plus(SECOND))
                                .where(LOCKER.ID_CONTAINER.eq(idContainer))
                                .execute());
    assertEquals(SMALL_MAX, lockersOf(idContainer));
  }

  /** A container changing to a type that requires more lockers, given them in the same transaction, is accepted. */
  @Test
  void changeOfTypeWithLockersCommits() {
    final long idContainer = commitContainer(idSmallType, FIRST);
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.update(CONTAINER).set(CONTAINER.ID_CONTAINER_TYPE, idLargeType)
                .where(CONTAINER.ID.eq(idContainer)).execute();
      insertLockers(dslContext, idContainer, SECOND);
    });
    assertEquals(LARGE_MIN, lockersOf(idContainer));
  }

  /** A locker moved between two containers that both stay within their bounds is accepted. */
  @Test
  void lockerMovedCommits() {
    final long idFrom = commitContainer(idSmallType, FIRST, SECOND);
    final long idTo = commitContainer(idSmallType, FIRST);
    briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(LOCKER).set(LOCKER.ID_CONTAINER, idTo)
                                .where(LOCKER.ID_CONTAINER.eq(idFrom).and(LOCKER.POSITION.eq(SECOND)))
                                .execute());
    assertEquals(1, lockersOf(idFrom));
    assertEquals(2, lockersOf(idTo));
  }

  /** The deletion of a container, after its lockers, is accepted: the container is gone. */
  @Test
  void containerDeletionCommits() {
    final long idContainer = commitContainer(idSmallType, FIRST, SECOND);
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(LOCKER).where(LOCKER.ID_CONTAINER.eq(idContainer)).execute();
      dslContext.deleteFrom(CONTAINER).where(CONTAINER.ID.eq(idContainer)).execute();
    });
    assertEquals(0, lockersOf(idContainer));
  }

  /** Widening the bounds of a type, which its containers still satisfy, is accepted. */
  @Test
  void wideningTheBoundsCommits() {
    final long idContainer = commitContainer(idSmallType, FIRST);
    briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(CONTAINER_TYPE).set(CONTAINER_TYPE.MAX_LOCKERS, LARGE_MAX)
                                .where(CONTAINER_TYPE.ID.eq(idSmallType)).execute());
    assertEquals(1, lockersOf(idContainer));
  }

  // *******************************************************************************************************************
  // Refused transactions
  // *******************************************************************************************************************

  /** A container committed without locker is refused. */
  @Test
  void containerWithoutLockerRefused() {
    assertRefused(() -> commitContainer(idSmallType));
  }

  /** A container committed with more lockers than its type allows is refused. */
  @Test
  void containerWithTooManyLockersRefused() {
    assertRefused(() -> commitContainer(idSmallType, FIRST, SECOND, THIRD));
  }

  /** Removing the last locker of a container is refused; the container keeps it. */
  @Test
  void lastLockerDeletionRefused() {
    final long idContainer = commitContainer(idSmallType, FIRST);
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.deleteFrom(LOCKER).where(LOCKER.ID_CONTAINER.eq(idContainer)).execute()));
    assertEquals(1, lockersOf(idContainer));
  }

  /** Moving the only locker of a container to another one is refused: the first one would be empty. */
  @Test
  void lockerMovedOutRefused() {
    final long idFrom = commitContainer(idSmallType, FIRST);
    final long idTo = commitContainer(idSmallType, FIRST);
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(LOCKER).set(LOCKER.ID_CONTAINER, idTo).set(LOCKER.POSITION, SECOND)
                                .where(LOCKER.ID_CONTAINER.eq(idFrom))
                                .execute()));
    assertEquals(1, lockersOf(idFrom));
  }

  /** A container changing to a type that requires more lockers than it holds is refused. */
  @Test
  void changeOfTypeRefused() {
    final long idContainer = commitContainer(idSmallType, FIRST);
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(CONTAINER).set(CONTAINER.ID_CONTAINER_TYPE, idLargeType)
                                .where(CONTAINER.ID.eq(idContainer)).execute()));
  }

  /** Narrowing the bounds of a type below the lockers of one of its containers is refused. */
  @Test
  void narrowingTheBoundsRefused() {
    commitContainer(idSmallType, FIRST, SECOND);
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(CONTAINER_TYPE).set(CONTAINER_TYPE.MAX_LOCKERS, SMALL_MIN)
                                .where(CONTAINER_TYPE.ID.eq(idSmallType)).execute()));
  }

  /** Two lockers of a container at the same position are refused at the commit. */
  @Test
  void samePositionRefused() {
    CommitRefusals.assertRefused(CommitRefusals.UNIQUE_VIOLATION, UNIQUE_POSITION,
                                 () -> commitContainer(idSmallType, FIRST, FIRST));
  }

}
