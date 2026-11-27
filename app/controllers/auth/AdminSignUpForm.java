package controllers.auth;

import controllers.forms.ValidatableWithAccountsRepository;
import controllers.forms.ValidateWithAccountsRepository;
import database.Constraints;
import play.data.validation.Constraints.Email;
import play.data.validation.Constraints.MaxLength;
import play.data.validation.Constraints.MinLength;
import play.data.validation.Constraints.Required;
import play.data.validation.ValidationError;
import repositories.AccountsRepository;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

import static controllers.accounts.AccountsController.nbvcxz;

/**
 * The {@code AdminSignUpForm} holds the data submitted to create the first administrator account. Besides the field
 * constraints, its {@link #validate(AccountsRepository)} method checks that the e-mail address is not already used,
 * that the password is strong enough and that it has been repeated identically.
 */
@ValidateWithAccountsRepository
public final class AdminSignUpForm implements ValidatableWithAccountsRepository<List<ValidationError>> {

  /** The message key to display the error that the field is required. */
  private static final String ERROR_REQUIRED = "error.required";

  /** The first name. */
  @Required
  @MaxLength(Constraints.NAME_DOMAIN_LENGTH)
  private String firstname;

  /** The last name. */
  @Required
  @MaxLength(Constraints.NAME_DOMAIN_LENGTH)
  private String lastname;

  /** The e-mail address. */
  @Required
  @MaxLength(Constraints.EMAIL_DOMAIN_LENGTH)
  @Email
  private String email;

  /** The password. */
  @Required
  @MinLength(Constraints.PASSWORD_MIN_LENGTH)
  private String password;

  /** The password repetition. */
  @Required
  private String passwordRepetition;

  /** @return the first name. */
  public String getFirstname() {
    return firstname;
  }

  /** @return the last name. */
  public String getLastname() {
    return lastname;
  }

  /**
   * Sets the first name.
   *
   * @param firstname the first name.
   */
  public void setFirstname(final String firstname) {
    this.firstname = firstname;
  }

  /**
   * Sets the last name.
   *
   * @param lastname the last name.
   */
  public void setLastname(final String lastname) {
    this.lastname = lastname;
  }

  /** @return the e-mail address. */
  public String getEmail() {
    return email;
  }

  /**
   * Sets the e-mail address.
   *
   * @param email the e-mail address.
   */
  public void setEmail(final String email) {
    this.email = email;
  }

  /** @return the password. */
  public String getPassword() {
    return password;
  }

  /**
   * Sets the password.
   *
   * @param password the password.
   */
  public void setPassword(final String password) {
    this.password = password;
  }

  /** @return the password repetition. */
  public String getPasswordRepetition() {
    return passwordRepetition;
  }

  /**
   * Sets the password repetition.
   *
   * @param passwordRepetition the password repetition.
   */
  public void setPasswordRepetition(final String passwordRepetition) {
    this.passwordRepetition = passwordRepetition;
  }

  /**
   * Validates the form: the names, the e-mail address and the password are required, the e-mail address must not be
   * in use, the password must be strong enough and repeated. A field absent from the request is {@code null}: it is
   * reported as required, and the checks depending on it are skipped.
   *
   * @param accountsRepository the {@link AccountsRepository}, to check that the e-mail address is not in use.
   *
   * @return the {@link ValidationError} instances, in the order of the fields; empty if the form is valid.
   */
  @Override
  public List<ValidationError> validate(final AccountsRepository accountsRepository) {
    final List<ValidationError> errors = new LinkedList<>();

    if (isBlank(firstname)) {
      errors.add(new ValidationError("firstname", ERROR_REQUIRED));
    }

    if (isBlank(lastname)) {
      errors.add(new ValidationError("lastname", ERROR_REQUIRED));
    }

    if (isBlank(email)) {
      errors.add(new ValidationError("email", ERROR_REQUIRED));
    } else if (accountsRepository.emailAlreadyExists(email)) {
      errors.add(new ValidationError("email", "auth.signup.error.email.exist"));
    }

    if (isBlank(password)) {
      errors.add(new ValidationError("password", ERROR_REQUIRED));
      return errors;
    }

    final var nbvcxz = nbvcxz(nullToEmpty(firstname), nullToEmpty(lastname), nullToEmpty(email));
    if (nbvcxz.estimate(password).getBasicScore() < Constraints.PASSWORD_MIN_STRENGTH) {
      errors.add(new ValidationError("password", "auth.signup.error.password.weak",
                                     Collections.singletonList(Constraints.PASSWORD_MIN_STRENGTH)));
    }

    if (!password.equals(passwordRepetition)) {
      errors.add(new ValidationError("passwordRepetition", "auth.signup.error.passwordRepetition.mismatch"));
    }
    return errors;
  }

  /**
   * @param value a field of the form, possibly {@code null}.
   *
   * @return {@code true} if the field is {@code null} or blank.
   */
  private static boolean isBlank(final String value) {
    return value == null || value.isBlank();
  }

  /**
   * @param value a field of the form, possibly {@code null}.
   *
   * @return the field, or an empty string if it is {@code null}.
   */
  private static String nullToEmpty(final String value) {
    return value == null ? "" : value;
  }

}
