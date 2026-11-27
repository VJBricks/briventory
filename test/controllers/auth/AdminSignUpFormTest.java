package controllers.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.data.validation.ValidationError;
import repositories.AccountsRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the validation of {@link AdminSignUpForm}, the {@link AccountsRepository} being a Mockito mock: a
 * complete and strong form is valid, and a form whose fields are missing ({@code null}, as Play leaves the fields that
 * are absent from the request) is reported field by field, never with an exception.
 */
@DisplayName("AdminSignUpForm")
class AdminSignUpFormTest {

  /** A password strong enough for {@link database.Constraints#PASSWORD_MIN_STRENGTH}. */
  private static final String STRONG_PASSWORD = "Tr0mbone-Gal@xy-Quokka-1987";

  /** The mocked {@link AccountsRepository}. */
  private AccountsRepository accountsRepository;

  /** Creates the mock: no e-mail address exists. */
  @BeforeEach
  void setUp() {
    accountsRepository = mock(AccountsRepository.class);
    when(accountsRepository.emailAlreadyExists(anyString())).thenReturn(false);
  }

  /**
   * Builds a form.
   *
   * @param firstname the first name.
   * @param lastname the last name.
   * @param email the e-mail address.
   * @param password the password.
   * @param repetition the repetition of the password.
   *
   * @return the form.
   */
  private static AdminSignUpForm form(final String firstname, final String lastname, final String email,
                                     final String password, final String repetition) {
    final AdminSignUpForm form = new AdminSignUpForm();
    form.setFirstname(firstname);
    form.setLastname(lastname);
    form.setEmail(email);
    form.setPassword(password);
    form.setPasswordRepetition(repetition);
    return form;
  }

  /**
   * Lists the fields of the errors.
   *
   * @param errors the errors.
   *
   * @return the field of each error, in order.
   */
  private static List<String> fields(final List<ValidationError> errors) {
    return errors.stream().map(ValidationError::key).toList();
  }

  /** A complete form with a strong, repeated password has no error. */
  @Test
  @DisplayName("A complete form is valid")
  void testCompleteFormIsValid() {
    final List<ValidationError> errors =
        form("Ada", "Lovelace", "ada@example.org", STRONG_PASSWORD, STRONG_PASSWORD).validate(accountsRepository);
    assertTrue(errors.isEmpty(), () -> "unexpected errors: " + fields(errors));
  }

  /** A form whose fields are all missing reports each required field, without throwing. */
  @Test
  @DisplayName("Missing fields are reported, never thrown")
  void testMissingFieldsAreReported() {
    final AdminSignUpForm form = form(null, null, null, null, null);
    final List<ValidationError> errors = assertDoesNotThrow(() -> form.validate(accountsRepository));
    assertEquals(List.of("firstname", "lastname", "email", "password"), fields(errors));
    verify(accountsRepository, never()).emailAlreadyExists(anyString());
  }

  /** An e-mail address already used is reported on the field {@code email}. */
  @Test
  @DisplayName("An e-mail address in use is reported")
  void testEmailInUseIsReported() {
    when(accountsRepository.emailAlreadyExists("ada@example.org")).thenReturn(true);
    final List<ValidationError> errors =
        form("Ada", "Lovelace", "ada@example.org", STRONG_PASSWORD, STRONG_PASSWORD).validate(accountsRepository);
    assertEquals(List.of("email"), fields(errors));
  }

  /** A weak password and a different repetition are both reported. */
  @Test
  @DisplayName("A weak or unrepeated password is reported")
  void testWeakAndUnrepeatedPassword() {
    final List<ValidationError> errors =
        form("Ada", "Lovelace", "ada@example.org", "abc", "abd").validate(accountsRepository);
    assertEquals(List.of("password", "passwordRepetition"), fields(errors));
  }

  /** A form giving only a password reports the missing names and address, its strength estimated without them. */
  @Test
  @DisplayName("A password alone is estimated without the missing fields")
  void testPasswordAlone() {
    final List<ValidationError> errors =
        form(null, null, null, STRONG_PASSWORD, STRONG_PASSWORD).validate(accountsRepository);
    assertEquals(List.of("firstname", "lastname", "email"), fields(errors));
  }

}
