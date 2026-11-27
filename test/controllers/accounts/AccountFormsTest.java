package controllers.accounts;

import at.favre.lib.crypto.bcrypt.BCrypt;
import models.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.data.validation.ValidationError;
import repositories.AccountsRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the validation of the forms of the account settings: {@link EmailForm}, {@link NameForm},
 * {@link CredentialsForm} and the forms of the tokens of BrickLink, BrickSet and Rebrickable. The
 * {@link AccountsRepository} and the {@link Account} are Mockito mocks: neither the application nor the database is
 * needed.
 */
@DisplayName("Account settings forms")
class AccountFormsTest {

  /** The identifier of the account of the tests. */
  private static final long ID = 42L;
  /** The current password of the account of the tests. */
  private static final String PASSWORD = "Current-Passw0rd";
  /** A password strong enough for {@link database.Constraints#PASSWORD_MIN_STRENGTH}. */
  private static final String STRONG_PASSWORD = "Tr0mbone-Gal@xy-Quokka-1987";
  /** The bcrypt cost of the hash of the tests, the lowest bcrypt accepts. */
  private static final int COST = 4;

  /** The mocked repository of the accounts. */
  private AccountsRepository accountsRepository;
  /** The mocked account of the tests. */
  private Account account;

  /** Creates the mocks: the account exists, with its names, address and password. */
  @BeforeEach
  void prepare() {
    accountsRepository = mock(AccountsRepository.class);
    account = mock(Account.class);
    when(account.getFirstname()).thenReturn("Ada");
    when(account.getLastname()).thenReturn("Lovelace");
    when(account.getEmail()).thenReturn("ada@example.org");
    when(account.getPassword()).thenReturn(BCrypt.withDefaults().hashToString(COST, PASSWORD.toCharArray()));
  }

  /**
   * Lists the fields of the errors.
   *
   * @param errors the errors.
   *
   * @return the field of each error, in order ({@code null} for an error of the whole form).
   */
  private static List<String> fields(final List<ValidationError> errors) {
    return errors.stream().map(ValidationError::key).toList();
  }

  /**
   * Builds a credentials form for the account of the tests.
   *
   * @param current the current password.
   * @param newPassword the new password.
   * @param repetition the repetition of the new password.
   *
   * @return the form.
   */
  private static CredentialsForm credentials(final String current, final String newPassword,
                                             final String repetition) {
    final CredentialsForm form = new CredentialsForm(ID);
    form.setCurrentPassword(current);
    form.setNewPassword(newPassword);
    form.setNewPasswordRepeated(repetition);
    return form;
  }

  /** An e-mail address for an account that does not exist reports the account, and the blank address. */
  @Test
  void emailOfUnknownAccount() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.empty());

    assertEquals(Arrays.asList(null, "email"),
                 fields(new EmailForm(ID, " ").validate(accountsRepository)));
  }

  /** An e-mail address used by another account is reported. */
  @Test
  void emailInUse() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.of(account));
    when(accountsRepository.emailAlreadyExists(account, "used@example.org")).thenReturn(true);
    when(accountsRepository.validate(any())).thenReturn(List.of());

    assertEquals(List.of("email"), fields(new EmailForm(ID, "used@example.org").validate(accountsRepository)));
  }

  /** A blank last name is reported, a blank first name too. */
  @Test
  void blankNames() {
    assertEquals(List.of("firstname", "lastname"), fields(new NameForm(" ", "").validate(accountsRepository)));
    assertEquals(List.of("lastname"), fields(new NameForm("Ada", " ").validate(accountsRepository)));
  }

  /** Credentials for an account that does not exist report the account only. */
  @Test
  void credentialsOfUnknownAccount() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.empty());

    assertEquals(Collections.singletonList(null),
                 fields(credentials(PASSWORD, STRONG_PASSWORD, STRONG_PASSWORD).validate(accountsRepository)));
  }

  /** Credentials without new password are left to the required constraint: nothing else is checked. */
  @Test
  void credentialsWithoutNewPassword() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.of(account));

    assertTrue(credentials(PASSWORD, null, null).validate(accountsRepository).isEmpty());
  }

  /** A weak new password and a different repetition are both reported. */
  @Test
  void weakAndUnrepeatedPassword() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.of(account));
    when(accountsRepository.validate(any())).thenReturn(List.of());

    assertEquals(List.of("newPassword", "newPasswordRepeated"),
                 fields(credentials(PASSWORD, "abc", "abd").validate(accountsRepository)));
  }

  /** The right current password and a strong, repeated new password give no error. */
  @Test
  void validCredentials() {
    when(accountsRepository.findById(ID)).thenReturn(Optional.of(account));
    when(accountsRepository.validate(any())).thenReturn(List.of());

    assertTrue(credentials(PASSWORD, STRONG_PASSWORD, STRONG_PASSWORD).validate(accountsRepository).isEmpty());
  }

  /** The forms of the tokens add no check of their own to their constraints. */
  @Test
  void tokensFormsHaveNoCheckOfTheirOwn() {
    assertTrue(new BrickLinkTokensForm().validate().isEmpty());
    assertTrue(new BrickSetTokensForm().validate().isEmpty());
    assertTrue(new RebrickableTokensForm().validate().isEmpty());
  }

}
