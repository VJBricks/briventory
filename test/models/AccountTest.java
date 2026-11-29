package models;

import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import jupiter.TestResources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import orm.PersistenceException;
import repositories.AccountsRepository;

import java.util.LinkedList;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the persistence of {@link Account} instances through the {@link AccountsRepository}: insertion
 * and deletion, validation failures (missing or empty names, e-mail address and password, malformed e-mail address),
 * refusal to delete every account, and locking / unlocking.
 * <p>The tests run against the shared Play application started by the JUnit extension (see
 * {@link J5WithApplication}), so they need the PostgreSQL database of the test configuration to be running and
 * initialized. The accounts created are deleted after each test.
 * <p>They hold {@link TestResources#ACCOUNTS}: they never run beside another test creating or deleting accounts.
 */
@ResourceLock(TestResources.ACCOUNTS)
class AccountTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Test data
  // *******************************************************************************************************************
  /** The e-mail address of the active administrator created if the database has none. */
  private static final String BRUCE_EMAIL = "bruce.wayne@night.gotham.com";
  /** The first name of the active administrator created if the database has none. */
  private static final String BRUCE_FIRSTNAME = "Bruce";
  /** The last name of the active administrator created if the database has none. */
  private static final String BRUCE_LASTNAME = "Wayne";
  /** The clear password of the active administrator created if the database has none. */
  private static final String BRUCE_PASS = "I am Batman !!";

  /** The e-mail address of the valid account inserted then removed. */
  private static final String HARLEY_EMAIL = "harley.quinn@vilain.gotham.com";
  /** The first name of the valid account inserted then removed. */
  private static final String HARLEY_FIRSTNAME = "Harley";
  /** The last name of the valid account inserted then removed. */
  private static final String HARLEY_LASTNAME = "Quinn";
  /** The clear password of the valid account inserted then removed. */
  private static final String HARLEY_PASS = "hquinn685";

  /** The e-mail address of the invalid accounts, whose persistence must fail. */
  private static final String CANARY_EMAIL = "black.canary@city.gotham.com";
  /** The first name of the invalid accounts, whose persistence must fail. */
  private static final String CANARY_FIRSTNAME = "Black";
  /** The last name of the invalid accounts, whose persistence must fail. */
  private static final String CANARY_LASTNAME = "Canary";
  /** The clear password of the invalid accounts, whose persistence must fail. */
  private static final String CANARY_PASS = "canary23Black";

  /** The e-mail address of the account locked then unlocked. */
  private static final String AQUAMAN_EMAIL = "aquaman@city.gotham.com";
  /** The first name of the account locked then unlocked. */
  private static final String AQUAMAN_FIRSTNAME = "Aquaman";
  /** The last name of the account locked then unlocked. */
  private static final String AQUAMAN_LASTNAME = "Of The Ocean";
  /** The clear password of the account locked then unlocked. */
  private static final String AQUAMAN_PASS = "aquaman33";

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************
  /** The injected {@link AccountsRepository} instance. */
  private AccountsRepository accountsRepository;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifiers of the accounts created by the current test, deleted by {@link #tearDown()}. */
  private final LinkedList<Long> ids = new LinkedList<>();

  // *******************************************************************************************************************
  // Global test methods.
  // *******************************************************************************************************************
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
      accountsRepository.findByEmail(CANARY_EMAIL).ifPresent(accountsRepository::delete);
      accountsRepository.findByEmail(AQUAMAN_EMAIL).ifPresent(accountsRepository::delete);
    });
  }

  // *******************************************************************************************************************
  // Test methods.
  // *******************************************************************************************************************

  /** A valid account is persisted, found by its e-mail address, then deleted without error. */
  @Test
  void accountInsertRemove() {
    assertNotNull(accountsRepository);
    assertDoesNotThrow(() -> {
      Account account = new Account().setFirstname(HARLEY_FIRSTNAME)
                                     .setLastname(HARLEY_LASTNAME)
                                     .setEmail(HARLEY_EMAIL)
                                     .setClearPassword(HARLEY_PASS);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });

    final var harley = accountsRepository.findByEmail(HARLEY_EMAIL);
    assertTrue(harley.isPresent());
    assertEquals(HARLEY_EMAIL, harley.get().getEmail());

    assertDoesNotThrow(() -> accountsRepository.delete(harley.get()));
  }

  /** An account without first name nor last name is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertMissingName() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setEmail(CANARY_EMAIL)
                                     .setClearPassword(CANARY_PASS);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An account with an empty first name and last name is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertEmptyName() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname("")
                                     .setLastname("")
                                     .setEmail(CANARY_EMAIL)
                                     .setClearPassword(CANARY_PASS);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An account without e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertMissingEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(CANARY_FIRSTNAME)
                                     .setLastname(CANARY_LASTNAME)
                                     .setClearPassword(CANARY_PASS);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An account with an empty e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertEmptyEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(CANARY_FIRSTNAME)
                                     .setLastname(CANARY_LASTNAME)
                                     .setEmail("")
                                     .setClearPassword(CANARY_PASS);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An account with a malformed e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertBadEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(CANARY_FIRSTNAME)
                                     .setLastname(CANARY_LASTNAME)
                                     .setEmail("black.canary-city.gc")
                                     .setClearPassword(CANARY_PASS);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An account without password is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertMissingPassword() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account user = new Account().setFirstname(CANARY_FIRSTNAME)
                                  .setLastname(CANARY_LASTNAME)
                                  .setEmail(CANARY_EMAIL);

      accountsRepository.persist(user);
      if (user.getId() != null && !ids.contains(user.getId())) {
        ids.add(user.getId());
      }
    });
  }

  /** An account with an empty password is refused with a {@link PersistenceException}. */
  @Test
  void accountInsertEmptyPassword() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(CANARY_FIRSTNAME)
                                     .setLastname(CANARY_LASTNAME)
                                     .setEmail(CANARY_EMAIL)
                                     .setClearPassword("");
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /**
   * Deleting every account at once is refused by the database at the commit, the last active administrator being
   * protected by the trigger {@code trg_has_administrator}.
   */
  @Test
  void accountRemoveAll() {
    assertNotNull(accountsRepository);
    final var accounts = accountsRepository.getAll();
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, "trg_has_administrator",
                                 () -> accountsRepository.delete(accounts));
  }

  /**
   * A new account is not locked; once locked and persisted it is listed among the locked accounts, and no longer once
   * unlocked.
   */
  @Test
  void accountLockUnlock() {
    assertNotNull(accountsRepository);

    assertDoesNotThrow(() -> {
      Account account = new Account().setFirstname(AQUAMAN_FIRSTNAME)
                                     .setLastname(AQUAMAN_LASTNAME)
                                     .setEmail(AQUAMAN_EMAIL)
                                     .setClearPassword(AQUAMAN_PASS);

      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
      assertFalse(account.isLocked());
      assertFalse(accountsRepository.getLockedAccounts().contains(account));

      account.setLocked(true);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
      assertTrue(account.isLocked());
      assertTrue(accountsRepository.getLockedAccounts().contains(account));

      account.setLocked(false);
      accountsRepository.persist(account);
      if (account.getId() != null && !ids.contains(account.getId())) {
        ids.add(account.getId());
      }
      assertFalse(account.isLocked());
      assertFalse(accountsRepository.getLockedAccounts().contains(account));
    });

  }

}
