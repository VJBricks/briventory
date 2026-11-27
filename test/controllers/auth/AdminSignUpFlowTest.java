package controllers.auth;

import controllers.ErrorsController;
import jupiter.J5WithApplication;
import models.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import play.api.test.CSRFTokenHelper;
import play.data.FormFactory;
import play.i18n.MessagesApi;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.AccountsRepository;
import services.security.SecurityLogger;
import services.security.SignInThrottle;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests of {@link PublicAuthController} in the states the shared database cannot take, and of its small rules: the
 * sign-up of the first administrator while no active administrator exists (page, invalid and valid submissions), the
 * sign-in page given a blank redirection, and the check that a redirection stays inside the application.
 * <p>The controller is built with a Mockito mock of {@link AccountsRepository}, so that no administrator exists and
 * nothing is written; the templates, the forms, the messages and the other services come from the shared Play
 * application ({@link J5WithApplication}).</p>
 */
@DisplayName("PublicAuthController: administrator sign-up and redirections")
class AdminSignUpFlowTest extends J5WithApplication {

  /** A password strong enough for {@link database.Constraints#PASSWORD_MIN_STRENGTH}. */
  private static final String STRONG_PASSWORD = "Tr0mbone-Gal@xy-Quokka-1987";
  /** The path of the administrator sign-up. */
  private static final String ADMIN_SIGN_UP = "/auth/admin/signup";

  /** The mocked repository of the accounts: no active administrator, no e-mail address in use. */
  private AccountsRepository accountsRepository;
  /** The controller under test. */
  private PublicAuthController controller;

  /** Builds the controller with the mocked repository. */
  @BeforeEach
  void prepare() {
    accountsRepository = mock(AccountsRepository.class);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(false);
    when(accountsRepository.emailAlreadyExists(anyString())).thenReturn(false);
    controller = new PublicAuthController(instanceOf(MessagesApi.class), instanceOf(FormFactory.class),
                                          accountsRepository, instanceOf(SessionHelper.class),
                                          instanceOf(views.html.auth.signIn.class),
                                          instanceOf(views.html.auth.adminSignUp.class),
                                          instanceOf(SecurityLogger.class), instanceOf(ErrorsController.class),
                                          instanceOf(SignInThrottle.class));
  }

  /**
   * Builds a submission of the administrator sign-up, with its CSRF token.
   *
   * @param fields the fields of the form.
   *
   * @return the request.
   */
  private static Http.Request submission(final Map<String, String> fields) {
    return CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest(Helpers.POST, ADMIN_SIGN_UP).bodyForm(fields)).build();
  }

  /** Without active administrator, the sign-up page is shown. */
  @Test
  void signUpPageIsOpen() {
    final Http.Request request = CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest(Helpers.GET, ADMIN_SIGN_UP)).build();

    assertEquals(Http.Status.OK, controller.adminSignUp(request).status());
  }

  /** An invalid sign-up is answered by the form and its errors, and creates nothing. */
  @Test
  void invalidSignUp() {
    final Result result = controller.doAdminSignUp(submission(Map.of("firstname", "Ada")));

    assertEquals(Http.Status.BAD_REQUEST, result.status());
    verify(accountsRepository, never()).persist(any(Account.class));
  }

  /** A valid sign-up creates the administrator and redirects to the sign-in page. */
  @Test
  void validSignUp() {
    final Result result = controller.doAdminSignUp(submission(Map.of(
        "firstname", "Ada", "lastname", "Lovelace", "email", "ada@example.org",
        "password", STRONG_PASSWORD, "passwordRepetition", STRONG_PASSWORD)));

    assertEquals(Http.Status.SEE_OTHER, result.status());
    verify(accountsRepository).persist(any(Account.class));
  }

  /** A blank or missing redirection is ignored by the sign-in page, which is shown all the same. */
  @Test
  void signInWithoutRedirection() {
    final Http.Request request = CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest(Helpers.GET, "/auth/signin")).build();

    assertEquals(Http.Status.OK, controller.signIn(request, " ").status());
    assertEquals(Http.Status.OK, controller.signIn(request, null).status());
  }

  /**
   * A redirection outside the application is refused: missing, absolute, protocol-relative or not a path.
   *
   * @param url the redirection.
   */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"https://example.org", "//example.org", "/\\example.org", "storage"})
  void foreignRedirections(final String url) {
    assertFalse(PublicAuthController.isLocalPath(url));
  }

  /** A path of the application is a valid redirection. */
  @Test
  void localRedirection() {
    assertTrue(PublicAuthController.isLocalPath("/storage"));
  }

}
