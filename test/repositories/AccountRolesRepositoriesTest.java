package repositories;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Integration tests of {@link AdministratorsRepository} and {@link LockedAccountsRepository}, which read the rows
 * marking an account as administrator or as locked: an account of the test, neither administrator nor locked at first,
 * is read before and after being locked, and the administrator of the fixtures is found as such.
 * <p>The tests create an account: they hold {@link TestResources#ACCOUNTS} in read-write mode. They need the
 * PostgreSQL database of the test configuration, loaded with the fixtures.</p>
 */
@DisplayName("Administrators and locked accounts repositories")
@ResourceLock(TestResources.ACCOUNTS)
class AccountRolesRepositoriesTest extends J5WithApplication {

  /** The repository of the accounts. */
  private AccountsRepository accountsRepository;
  /** The account of the current test. */
  private Account account;

  /** Creates the account of the test, neither administrator nor locked. */
  @BeforeEach
  void createAccount() {
    accountsRepository = instanceOf(AccountsRepository.class);
    account = new Account().setFirstname("Account").setLastname("Roles")
                           .setEmail("roles." + UUID.randomUUID() + "@example.org")
                           .setClearPassword("Tr0ub4dor&3-Briventory-Roles").setAdministrator(false).setLocked(false);
    accountsRepository.persist(account);
  }

  /** Deletes the account of the test. */
  @AfterEach
  void deleteAccount() {
    accountsRepository.findById(account.getId()).ifPresent(accountsRepository::delete);
  }

  /** The administrator of the fixtures is found as an administrator; the account of the test is not. */
  @Test
  @DisplayName("Administrators are found, other accounts are not")
  void testAdministrators() {
    final AdministratorsRepository repository = instanceOf(AdministratorsRepository.class);
    assertNotNull(repository.findByAccount(accountsRepository.getAdministrators().getFirst()));
    assertNull(repository.findByAccount(account));
  }

  /** The account of the test is found locked only once it has been locked. */
  @Test
  @DisplayName("Locked accounts are found once locked")
  void testLockedAccounts() {
    final LockedAccountsRepository repository = instanceOf(LockedAccountsRepository.class);
    assertNull(repository.findByAccount(account));
    accountsRepository.persist(account.setLocked(true));
    assertNotNull(repository.findByAccount(account));
  }

}
