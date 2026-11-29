package repositories;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import models.ColorsSource;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.db.Database;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the queries of {@link AccountsRepository} about the roles of the accounts: whether an account is
 * an administrator, whether it is the last active administrator (both variants of the query), whether an e-mail
 * address is in use, and the deletion of several accounts at once. An account of the test, neither administrator nor
 * locked, is compared with the single administrator of the fixtures. The source of colours an account prefers, the
 * deported attribute {@code account_color_source}, is persisted, changed and removed.
 * <p>The tests create accounts and rely on the fixtures holding one active administrator: they hold
 * {@link TestResources#ACCOUNTS} in read-write mode, so that no other test adds or removes an administrator meanwhile.
 * They need the PostgreSQL database of the test configuration, loaded with the fixtures.</p>
 */
@DisplayName("AccountsRepository")
@ResourceLock(TestResources.ACCOUNTS)
class AccountsRepositoryTest extends J5WithApplication {

  /** The smallest identifier given to the colours sources of the tests, far above those of a sequence. */
  private static final long FIRST_SOURCE_ID = 2_000_000_000_000L;

  /** The repository under test. */
  private AccountsRepository accountsRepository;
  /** The account of the current test, neither administrator nor locked. */
  private Account account;
  /** The administrator of the fixtures. */
  private Account administrator;

  /**
   * Creates an account of the test.
   *
   * @return the persisted account.
   */
  private Account newAccount() {
    final Account created = new Account().setFirstname("Accounts").setLastname("Repository")
                                         .setEmail("accounts.repository." + UUID.randomUUID() + "@example.org")
                                         .setClearPassword("Tr0ub4dor&3-Briventory-Repository")
                                         .setAdministrator(false).setLocked(false);
    accountsRepository.persist(created);
    return created;
  }

  /** Creates the account of the test, and finds the administrator of the fixtures. */
  @BeforeEach
  void setUp() {
    accountsRepository = instanceOf(AccountsRepository.class);
    account = newAccount();
    administrator = accountsRepository.getAdministrators().getFirst();
  }

  /** Deletes the account of the test. */
  @AfterEach
  void tearDown() {
    accountsRepository.findById(account.getId()).ifPresent(accountsRepository::delete);
  }

  /**
   * Evaluates the transactional variant of {@link AccountsRepository#isLastActiveAdministrator(Account)}.
   *
   * @param candidate the account to check.
   *
   * @return the answer of the query run with a {@link org.jooq.DSLContext} of the test database.
   */
  private boolean isLastActiveAdministratorInContext(final Account candidate) {
    final play.db.ConnectionCallable<Boolean> query =
        connection -> accountsRepository.isLastActiveAdministrator(DSL.using(connection, SQLDialect.POSTGRES),
                                                                   candidate);
    return instanceOf(Database.class).withConnection(query);
  }

  /** The administrator of the fixtures is an administrator; the account of the test is not. */
  @Test
  @DisplayName("isAdministrator tells the administrators apart")
  void testIsAdministrator() {
    assertTrue(accountsRepository.isAdministrator(administrator));
    assertFalse(accountsRepository.isAdministrator(account));
  }

  /**
   * The single active administrator of the fixtures is the last one; the account of the test, not an administrator,
   * is not — whichever variant of the query answers.
   */
  @Test
  @DisplayName("isLastActiveAdministrator answers alike in both variants")
  void testIsLastActiveAdministrator() {
    assertTrue(accountsRepository.isLastActiveAdministrator(administrator), "the fixture administrator is the last");
    assertFalse(accountsRepository.isLastActiveAdministrator(account), "a plain account is not");
    assertTrue(isLastActiveAdministratorInContext(administrator));
    assertFalse(isLastActiveAdministratorInContext(account));
  }

  /** The e-mail address of an account is in use, whatever its case and surrounding blanks; a new one is not. */
  @Test
  @DisplayName("emailAlreadyExists ignores case and blanks")
  void testEmailAlreadyExists() {
    assertTrue(accountsRepository.emailAlreadyExists("  " + account.getEmail().toUpperCase() + " "));
    assertFalse(accountsRepository.emailAlreadyExists("nobody." + UUID.randomUUID() + "@example.org"));
  }

  /** Several accounts are deleted in one call. */
  @Test
  @DisplayName("Several accounts are deleted at once")
  void testDeleteSeveral() {
    final Account second = newAccount();
    final Account third = newAccount();
    accountsRepository.delete(List.of(second, third));
    final Predicate<Account> deleted = a -> accountsRepository.findById(a.getId()).isEmpty();
    assertTrue(deleted.test(second) && deleted.test(third));
  }


  /**
   * The source of colours an account prefers is written in {@code account_color_source}: read back once persisted,
   * replaced by another one, then removed, the account using the default source of the application again.
   */
  @Test
  @DisplayName("The preferred colours source is persisted, changed and removed")
  void testPreferredColorsSource() {
    final ColorsSourcesRepository sources = instanceOf(ColorsSourcesRepository.class);
    final ColorsSource first = newSource();
    final ColorsSource second = newSource();
    sources.persist(first);
    sources.persist(second);
    try {
      accountsRepository.persist(account.setColorSource(first));
      assertEquals(first.getId(), reloadedAccount().getColorsSource().map(ColorsSource::getId).orElseThrow());

      accountsRepository.persist(account.setIdColorSource(second.getId().value()));
      assertEquals(second.getId().value(), reloadedAccount().getIdColorSource());

      accountsRepository.persist(account.setIdColorSource(null));
      assertNull(reloadedAccount().getIdColorSource());
      assertEquals(Optional.empty(), reloadedAccount().getColorsSource());
    } finally {
      accountsRepository.persist(account.setIdColorSource(null));
      sources.delete(first);
      sources.delete(second);
    }
  }

  /** @return the account of the test, read again from the database. */
  private Account reloadedAccount() {
    return accountsRepository.findById(account.getId()).orElseThrow();
  }

  /** @return a new colours source, not persisted, with a unique name and a random identifier. */
  private static ColorsSource newSource() {
    return new ColorsSource(ThreadLocalRandom.current().nextLong(FIRST_SOURCE_ID, Long.MAX_VALUE),
                            "AccountsRepositoryTest " + UUID.randomUUID(), "https://example.org/" + UUID.randomUUID());
  }

}
