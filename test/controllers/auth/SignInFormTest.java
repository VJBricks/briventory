package controllers.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.data.validation.ValidationError;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link SignInForm#validate()}: a blank e-mail address and a blank password are reported as required.
 * No application is needed.
 */
@DisplayName("SignInForm")
class SignInFormTest {

  /**
   * Builds a form.
   *
   * @param email the e-mail address.
   * @param password the password.
   *
   * @return the form.
   */
  private static SignInForm form(final String email, final String password) {
    final SignInForm form = new SignInForm();
    form.setEmail(email);
    form.setPassword(password);
    return form;
  }

  /** A blank e-mail address and a blank password are both reported. */
  @Test
  void blankFieldsAreRequired() {
    final List<ValidationError> errors = form("  ", " ").validate();

    assertEquals(List.of("email", "password"), errors.stream().map(ValidationError::key).toList());
  }

  /** An e-mail address and a password give no error. */
  @Test
  void filledFormIsValid() {
    assertTrue(form("ada@example.org", "secret").validate().isEmpty());
  }

}
