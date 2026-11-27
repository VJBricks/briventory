package controllers.accounts;

import me.gosimple.nbvcxz.resources.ConfigurationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link AccountsController#nbvcxz(String...)}, the estimator of the strength of the passwords: it must
 * exclude the words of the account it is built for, and leave the default dictionaries of nbvcxz, shared by the whole
 * JVM, untouched (else every estimator would add to them, and the words of an account would weigh on the others).
 */
@DisplayName("Password strength estimator")
class PasswordStrengthTest {

  /** Building estimators does not change the default dictionaries of nbvcxz. */
  @Test
  @DisplayName("The default dictionaries stay untouched")
  void testDefaultDictionariesUntouched() {
    final int before = ConfigurationBuilder.getDefaultDictionaries().size();
    AccountsController.nbvcxz("ada", "lovelace", "ada@example.org");
    AccountsController.nbvcxz("grace", "hopper", "grace@example.org");
    assertEquals(before, ConfigurationBuilder.getDefaultDictionaries().size());
  }

  /** A password made of the words of the account is weaker than the same password estimated for another account. */
  @Test
  @DisplayName("The words of the account weaken a password using them")
  void testWordsOfTheAccountAreExcluded() {
    final String password = "AdaLovelaceAnalytical";
    final double own = AccountsController.nbvcxz("Ada", "Lovelace", "Analytical").estimate(password).getEntropy();
    final double other = AccountsController.nbvcxz("Grace", "Hopper", "Cobol").estimate(password).getEntropy();
    assertTrue(own < other, "own " + own + " < other " + other);
  }

}
