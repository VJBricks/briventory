package database;

import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import jupiter.TestResources;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.UUID;

import static jooq.Tables.ACCOUNT;
import static jooq.Tables.ADMINISTRATOR;
import static jooq.Tables.LOCKED_ACCOUNT;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.jooq.impl.DSL.selectFrom;

/**
 * Integration tests of the active administrator, enforced by the deferred constraint triggers
 * {@code trg_has_administrator} (database 0.3.0, function {@code private.trgfunc_has_administrator}): at the commit of
 * every transaction that removes or changes an administrator, or locks or changes a locked account, at least one
 * administrator is not locked, whatever the order of the writes within the transaction.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database} and the fixtures, which hold an active administrator. The rows are written through
 * {@link BriventoryDB}, in transactions (Invariant 2). Each test creates an account of its own, named after a UUID,
 * and deletes it afterwards. The tests change every administrator: they hold {@link TestResources#ACCOUNTS} in
 * read-write mode.</p>
 */
@DisplayName("Active administrator")
@ResourceLock(TestResources.ACCOUNTS)
class AdministratorTriggerTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The trigger that checks the active administrator. */
  private static final String TRIGGER = "trg_has_administrator";

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The identifier of the account of the current test. */
  private long idAccount;

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Creates the account of the current test, neither administrator nor locked. */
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
  }

  /** Deletes the account of the current test, with its roles (cascade). */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(
        dslContext -> dslContext.deleteFrom(ACCOUNT).where(ACCOUNT.ID.eq(idAccount)).execute());
  }

  // *******************************************************************************************************************
  // Helpers
  // *******************************************************************************************************************

  /**
   * Locks every administrator that is not locked yet.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   */
  private static void lockEveryAdministrator(final DSLContext dslContext) {
    dslContext.insertInto(LOCKED_ACCOUNT, LOCKED_ACCOUNT.ID_ACCOUNT)
              .select(dslContext.select(ADMINISTRATOR.ID_ACCOUNT)
                                .from(ADMINISTRATOR)
                                .whereNotExists(selectFrom(LOCKED_ACCOUNT)
                                                    .where(LOCKED_ACCOUNT.ID_ACCOUNT.eq(ADMINISTRATOR.ID_ACCOUNT))))
              .execute();
  }

  /** @return {@code true} if at least one administrator is not locked. */
  private boolean hasActiveAdministrator() {
    return briventoryDB.produceInConnection(
        dslContext -> dslContext.fetchExists(
            selectFrom(ADMINISTRATOR).whereNotExists(
                selectFrom(LOCKED_ACCOUNT).where(LOCKED_ACCOUNT.ID_ACCOUNT.eq(ADMINISTRATOR.ID_ACCOUNT)))));
  }

  /**
   * Asserts that a transaction is refused by the trigger {@value #TRIGGER}, and that an administrator is still active.
   *
   * @param transaction the transaction.
   */
  private void assertRefused(final Executable transaction) {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, TRIGGER, transaction);
    assertTrue(hasActiveAdministrator(), "an administrator is still active");
  }

  // *******************************************************************************************************************
  // Valid transactions
  // *******************************************************************************************************************

  /**
   * Locking every administrator while making the account of the test an administrator, in the same transaction, is
   * accepted: at the commit, the new administrator is active. The administrators are unlocked again afterwards, in
   * one transaction with the removal of the new administrator.
   */
  @Test
  void handOverCommits() {
    briventoryDB.consumeInTransaction(dslContext -> {
      lockEveryAdministrator(dslContext);
      dslContext.insertInto(ADMINISTRATOR, ADMINISTRATOR.ID_ACCOUNT).values(idAccount).execute();
    });
    assertTrue(hasActiveAdministrator());
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(LOCKED_ACCOUNT)
                .where(LOCKED_ACCOUNT.ID_ACCOUNT.in(dslContext.select(ADMINISTRATOR.ID_ACCOUNT).from(ADMINISTRATOR)))
                .execute();
      dslContext.deleteFrom(ADMINISTRATOR).where(ADMINISTRATOR.ID_ACCOUNT.eq(idAccount)).execute();
    });
    assertTrue(hasActiveAdministrator());
  }

  // *******************************************************************************************************************
  // Refused transactions
  // *******************************************************************************************************************

  /** Removing every administrator is refused. */
  @Test
  void removingEveryAdministratorRefused() {
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.deleteFrom(ADMINISTRATOR).execute()));
  }

  /** Locking every administrator is refused. */
  @Test
  void lockingEveryAdministratorRefused() {
    assertRefused(() -> briventoryDB.consumeInTransaction(AdministratorTriggerTest::lockEveryAdministrator));
  }

  /**
   * Keeping a single administrator and giving its role to the account of the test, locked in the same transaction, is
   * refused: the update of the account of an administrator is checked too.
   */
  @Test
  void movingTheRoleToALockedAccountRefused() {
    assertRefused(() -> briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.insertInto(LOCKED_ACCOUNT, LOCKED_ACCOUNT.ID_ACCOUNT).values(idAccount).execute();
      final Long kept = dslContext.select(ADMINISTRATOR.ID_ACCOUNT).from(ADMINISTRATOR).limit(1)
                                  .fetchOne(ADMINISTRATOR.ID_ACCOUNT);
      dslContext.deleteFrom(ADMINISTRATOR).where(ADMINISTRATOR.ID_ACCOUNT.ne(kept)).execute();
      dslContext.update(ADMINISTRATOR).set(ADMINISTRATOR.ID_ACCOUNT, idAccount)
                .where(ADMINISTRATOR.ID_ACCOUNT.eq(kept)).execute();
    }));
  }

}
