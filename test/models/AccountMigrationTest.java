package models;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import repositories.AccountsRepository;

import java.util.LinkedList;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the migration of an {@link Account} between the simple account and administrator roles, through
 * the {@link AccountsRepository}: the administrator flag is changed and the account persisted again.
 * <p>The tests run against the shared Play application started by the JUnit extension (see {@link J5WithApplication}),
 * so they need the PostgreSQL database of the test configuration to be running and initialized. The accounts created
 * are deleted after each test.
 * <p>They hold {@link TestResources#ACCOUNTS}: they never run beside another test creating or deleting accounts.
 */
@ResourceLock(TestResources.ACCOUNTS)
class AccountMigrationTest extends J5WithApplication {

  /** The e-mail address of the active administrator created if the database has none. */
  private static final String BRUCE_EMAIL = "bruce.wayne@night.gotham.com";
  /** The first name of the active administrator created if the database has none. */
  private static final String BRUCE_FIRSTNAME = "Bruce";
  /** The last name of the active administrator created if the database has none. */
  private static final String BRUCE_LASTNAME = "Wayne";
  /** The clear password of the active administrator created if the database has none. */
  private static final String BRUCE_PASS = "I am Batman !!";

  /** The e-mail address of the administrator turned into a simple account. */
  private static final String JOKER_EMAIL = "jocker@vilain.gotham.com";
  /** The first name of the administrator turned into a simple account. */
  private static final String JOKER_FIRSTNAME = "The";
  /** The last name of the administrator turned into a simple account. */
  private static final String JOKER_LASTNAME = "Joker";
  /** The clear password of the administrator turned into a simple account. */
  private static final String JOKER_PASS = "joker493";

  /** The e-mail address of the simple account turned into an administrator. */
  private static final String HARLEY_EMAIL = "harley.quinn@vilain.gotham.com";
  /** The first name of the simple account turned into an administrator. */
  private static final String HARLEY_FIRSTNAME = "Harley";
  /** The last name of the simple account turned into an administrator. */
  private static final String HARLEY_LASTNAME = "Quinn";
  /** The clear password of the simple account turned into an administrator. */
  private static final String HARLEY_PASS = "h_quinn685";

  /** The injected {@link AccountsRepository} instance. */
  private AccountsRepository accountsRepository;

  /** The identifiers of the accounts created by the current test, deleted by {@link #tearDown()}. */
  private final LinkedList<Long> ids = new LinkedList<>();

  /**
   * Injects the {@link AccountsRepository} on the first call, and creates an active administrator if the database has
   * none, so that the other accounts can be deleted.
   */
  @BeforeEach
  public void setUp() {
    assertDoesNotThrow(() -> {
      if (accountsRepository == null) {
        accountsRepository = instanceOf(AccountsRepository.class);
      }
      assertNotNull(accountsRepository);
      ids.clear();

      if (!accountsRepository.hasActiveAdministrator()) {
        Account account = new Account().setFirstname(BRUCE_FIRSTNAME)
                                       .setLastname(BRUCE_LASTNAME)
                                       .setEmail(BRUCE_EMAIL)
                                       .setClearPassword(BRUCE_PASS)
                                       .setAdministrator(true)
                                       .setLocked(false);
        accountsRepository.persist(account);
      }
    });
  }

  /** Deletes the accounts created by the current test, by identifier and by e-mail address. */
  @AfterEach
  public void tearDown() {
    assertDoesNotThrow(() -> {
      assertNotNull(accountsRepository);
      ids.forEach(id -> accountsRepository.findById(id).ifPresent(accountsRepository::delete));
      accountsRepository.findByEmail(HARLEY_EMAIL).ifPresent(accountsRepository::delete);
      accountsRepository.findByEmail(JOKER_EMAIL).ifPresent(accountsRepository::delete);
    });
  }

  /** A simple account, once flagged as administrator and persisted again, is listed among the administrators. */
  @Test
  void migrateAccountToAdmin() {
    assertNotNull(accountsRepository);

    Account account = new Account().setFirstname(HARLEY_FIRSTNAME)
                                   .setLastname(HARLEY_LASTNAME)
                                   .setEmail(HARLEY_EMAIL)
                                   .setClearPassword(HARLEY_PASS);

    assertDoesNotThrow(() -> {
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }

      account.setAdministrator(true);
      accountsRepository.persist(account);
      assertTrue(accountsRepository.getAdministrators().contains(account));
    });

  }

  /**
   * An administrator, once its flag is removed and it is persisted again, is still an account but no longer listed
   * among the administrators, also when reloaded from the database.
   */
  @Test
  void migrateAdminToAccount() {
    assertNotNull(accountsRepository);

    Account account = new Account().setFirstname(JOKER_FIRSTNAME)
                                   .setLastname(JOKER_LASTNAME)
                                   .setEmail(JOKER_EMAIL)
                                   .setClearPassword(JOKER_PASS)
                                   .setAdministrator(true);

    assertDoesNotThrow(() -> {
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }

      assertTrue(accountsRepository.getAll().contains(account));
      assertTrue(accountsRepository.getAdministrators().contains(account));

      account.setAdministrator(false);
      accountsRepository.persist(account);
      assertTrue(accountsRepository.getAll().contains(account));
      assertFalse(accountsRepository.getAdministrators().contains(account));

      accountsRepository.findByEmail(JOKER_EMAIL).ifPresent(u -> assertFalse(u.isAdministrator()));
    });

  }

}
