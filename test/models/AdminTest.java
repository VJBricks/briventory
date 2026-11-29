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
 * Integration tests of the persistence of administrator {@link Account} instances through the {@link
 * AccountsRepository}: insertion and deletion, validation failures (missing names, e-mail address and password,
 * malformed e-mail address), refusal to delete every administrator, and locking / unlocking.
 * <p>The tests run against the shared Play application started by the JUnit extension (see {@link J5WithApplication}),
 * so they need the PostgreSQL database of the test configuration to be running and initialized. The accounts created
 * are deleted after each test.
 * <p>They hold {@link TestResources#ACCOUNTS}: they never run beside another test creating or deleting accounts.
 */
@ResourceLock(TestResources.ACCOUNTS)
class AdminTest extends J5WithApplication {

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

  /** The e-mail address of the administrator locked then unlocked. */
  private static final String JOKER_EMAIL = "joker@vilain.gotham.com";
  /** The first name of the administrator locked then unlocked. */
  private static final String JOKER_FIRSTNAME = "The";
  /** The last name of the administrator locked then unlocked. */
  private static final String JOKER_LASTNAME = "Joker";
  /** The clear password of the administrator locked then unlocked. */
  private static final String JOKER_PASS = "joker493";

  /** The e-mail address of the valid administrator inserted then removed. */
  private static final String KATHY_EMAIL = "kathy.kane@city.gotham.com";
  /** The first name of the valid administrator inserted then removed. */
  private static final String KATHY_FIRSTNAME = "Kathy";
  /** The last name of the valid administrator inserted then removed. */
  private static final String KATHY_LASTNAME = "Kane";
  /** The clear password of the valid administrator inserted then removed. */
  private static final String KATHY_PASS = "kathy233";

  /** The e-mail address of the invalid administrators, whose persistence must fail. */
  private static final String BARBARA_EMAIL = "barbara.gordon@city.gotham.com";
  /** The first name of the invalid administrators, whose persistence must fail. */
  private static final String BARBARA_FIRSTNAME = "Barbara";
  /** The last name of the invalid administrators, whose persistence must fail. */
  private static final String BARBARA_LASTNAME = "Gordon";
  /** The clear password of the invalid administrators, whose persistence must fail. */
  private static final String BARBARA_PASS = "barbara4";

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
   * none, so that the other administrators can be deleted.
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
      accountsRepository.findByEmail(KATHY_EMAIL).ifPresent(accountsRepository::delete);
      accountsRepository.findByEmail(BARBARA_EMAIL).ifPresent(accountsRepository::delete);
      accountsRepository.findByEmail(JOKER_EMAIL).ifPresent(accountsRepository::delete);
    });
  }

  // *******************************************************************************************************************
  // Test methods.
  // *******************************************************************************************************************
  /** A valid administrator is persisted, found by its e-mail address, then deleted without error. */
  @Test
  void adminInsertRemove() {
    assertNotNull(accountsRepository);
    assertDoesNotThrow(() -> {
      Account account = new Account().setFirstname(KATHY_FIRSTNAME)
                                     .setLastname(KATHY_LASTNAME)
                                     .setEmail(KATHY_EMAIL)
                                     .setClearPassword(KATHY_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });

    final var kathy = accountsRepository.findByEmail(KATHY_EMAIL);
    assertTrue(kathy.isPresent());
    assertEquals(KATHY_EMAIL, kathy.get().getEmail());

    assertDoesNotThrow(() -> accountsRepository.delete(kathy.get()));
  }

  /** An administrator without first name is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertMissingFirstname() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setLastname(BARBARA_LASTNAME)
                                     .setEmail(BARBARA_EMAIL)
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator without last name is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertMissingLastname() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setEmail(BARBARA_EMAIL)
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator without first name nor last name is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertEmptyName() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setEmail(BARBARA_EMAIL)
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator without e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertMissingEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setLastname(BARBARA_LASTNAME)
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator with an empty e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertEmptyEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setLastname(BARBARA_LASTNAME)
                                     .setEmail("")
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator with a malformed e-mail address is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertBadEmail() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setLastname(BARBARA_LASTNAME)
                                     .setEmail("barbara.gordon-city.gc")
                                     .setClearPassword(BARBARA_PASS)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator without password is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertMissingPassword() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setLastname(BARBARA_LASTNAME)
                                     .setEmail(BARBARA_EMAIL)
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /** An administrator whose clear password is an empty string is refused with a {@link PersistenceException}. */
  @Test
  void adminInsertEmptyPassword() {
    assertNotNull(accountsRepository);
    assertThrows(PersistenceException.class, () -> { // NOSONAR
      Account account = new Account().setFirstname(BARBARA_FIRSTNAME)
                                     .setLastname(BARBARA_LASTNAME)
                                     .setEmail(BARBARA_EMAIL)
                                     .setClearPassword("")
                                     .setAdministrator(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
    });
  }

  /**
   * Deleting every administrator at once is refused by the database at the commit, the last active administrator being
   * protected by the trigger {@code trg_has_administrator}.
   */
  @Test
  void adminRemoveAll() {
    assertNotNull(accountsRepository);
    final var administrators = accountsRepository.getAdministrators();
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, "trg_has_administrator",
                                 () -> accountsRepository.delete(administrators));
  }

  /**
   * A new administrator is not locked; once locked and persisted it is reported as locked, and no longer once unlocked.
   */
  @Test
  void adminLockUnlock() {
    assertNotNull(accountsRepository);

    assertDoesNotThrow(() -> {
      Account account = new Account().setFirstname(JOKER_FIRSTNAME)
                                     .setLastname(JOKER_LASTNAME)
                                     .setEmail(JOKER_EMAIL)
                                     .setClearPassword(JOKER_PASS)
                                     .setAdministrator(true);

      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }

      assertFalse(accountsRepository.isLocked(account));

      account.setLocked(true);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
      assertTrue(accountsRepository.isLocked(account));

      account.setLocked(false);
      accountsRepository.persist(account);
      if (!ids.contains(account.getId())) {
        ids.add(account.getId());
      }
      assertFalse(accountsRepository.isLocked(account));
    });

  }

}
