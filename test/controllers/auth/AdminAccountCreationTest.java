package controllers.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;
import jupiter.J5WithApplication;
import models.Account;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the account created by the administrator sign-up ({@link PublicAuthController#newAdministrator}): it is an
 * administrator, it keeps the names and e-mail address of the form, and it stores the password hashed with bcrypt,
 * never in clear, so that the sign-in can verify it. The sign-up itself is closed while the administrator of the
 * fixtures exists, hence this test of the creation alone. The models need the shared Play application
 * ({@link J5WithApplication}); nothing is persisted.
 */
@DisplayName("Account of the administrator sign-up")
class AdminAccountCreationTest extends J5WithApplication {

  /** The password of the form. */
  private static final String PASSWORD = "Tr0mbone-Gal@xy-Quokka-1987";

  /** The account is an administrator, with the values of the form and a bcrypt hash of the password. */
  @Test
  @DisplayName("The administrator is created with a hashed password")
  void testNewAdministrator() {
    final AdminSignUpForm form = new AdminSignUpForm();
    form.setFirstname("Ada");
    form.setLastname("Lovelace");
    form.setEmail("ada@example.org");
    form.setPassword(PASSWORD);
    form.setPasswordRepetition(PASSWORD);

    final Account account = PublicAuthController.newAdministrator(form);

    assertTrue(account.isAdministrator());
    assertEquals("Ada", account.getFirstname());
    assertEquals("Lovelace", account.getLastname());
    assertEquals("ada@example.org", account.getEmail());
    assertNotEquals(PASSWORD, account.getPassword(), "the password is not stored in clear");
    assertTrue(BCrypt.verifyer().verify(PASSWORD.toCharArray(), account.getPassword()).verified,
               "the sign-in can verify the password");
  }

}
