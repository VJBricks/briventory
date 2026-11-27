package controllers.auth;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.AccountsRepository;
import services.security.SecurityEventCode;
import services.security.SecurityLogKey;
import services.security.SecurityLogLine;
import services.security.SecurityLogRecorder;
import services.security.SecurityLogger;
import services.security.SignInThrottle;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Functional tests of the security events written by the controllers ({@code SECURITY.md}, §3 to §5), and of the
 * refusals they guard: the requests are routed through the shared Play application ({@link J5WithApplication}), the
 * lines are read back from the logger of the security log ({@link SecurityLogRecorder}). Each test gives its requests a
 * client address of its own, so that it reads only its own lines.
 * <p>
 * A signed-in account of its own is created for each test (its password known, unlike the administrator of the
 * fixtures) and deleted after it; the tests hold the accounts in read-write mode ({@link TestResources#ACCOUNTS}). They
 * need the PostgreSQL database of the test configuration, loaded with the fixtures.
 */
@DisplayName("Security events")
@ResourceLock(TestResources.ACCOUNTS)
class SecurityEventsTest extends J5WithApplication {

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /** The e-mail address of the account of the tests. */
  private static final String EMAIL = "security.events@example.org";

  /** The e-mail address the account of the tests changes to. */
  private static final String NEW_EMAIL = "security.events.new@example.org";

  /** The password of the account of the tests. */
  private static final String PASSWORD = "Tr0ub4dor&3-Briventory-Security";

  /** A strong new password, accepted by the strength check of the credentials form. */
  private static final String NEW_PASSWORD = "Correct-Horse-Battery-Staple-2026!";

  /** The counter giving each test a client address of its own. */
  private static final AtomicInteger ADDRESSES = new AtomicInteger();

  /** The recorder of the security log. */
  private final SecurityLogRecorder recorder = SecurityLogRecorder.attach();

  /** The repository of the accounts. */
  private AccountsRepository accountsRepository;

  /** The account of the current test. */
  private Account account;

  /** The client address of the requests of the current test. */
  private String source;

  /** Creates the account of the test, and picks its client address. */
  @BeforeEach
  void createAccount() {
    accountsRepository = instanceOf(AccountsRepository.class);
    account = new Account().setFirstname("Security").setLastname("Events").setEmail(EMAIL).setClearPassword(PASSWORD)
                           .setAdministrator(false).setLocked(false);
    accountsRepository.persist(account);
    source = "203.0.113." + ADDRESSES.incrementAndGet();
  }

  /**
   * Deletes the account of the test, whatever its e-mail address became, and forgets its failed sign-ins, so that the
   * next test signing in with the same address is not throttled.
   */
  @AfterEach
  void deleteAccount() {
    instanceOf(SignInThrottle.class).recordSuccess(EMAIL);
    accountsRepository.findById(account.getId()).ifPresent(accountsRepository::delete);
  }

  // *******************************************************************************************************************
  // Requests
  // *******************************************************************************************************************

  /**
   * Builds a request of the test, from its client address.
   *
   * @param method the HTTP method.
   * @param uri    the URI.
   *
   * @return the request builder.
   */
  private Http.RequestBuilder request(final String method, final String uri) {
    return new Http.RequestBuilder().method(method).uri(uri).remoteAddress(source);
  }

  /**
   * Builds a form request of the test, carrying a valid CSRF token.
   *
   * @param uri  the URI.
   * @param form the fields of the form.
   *
   * @return the request builder.
   */
  private Http.RequestBuilder form(final String uri, final Map<String, String> form) {
    return CSRFTokenHelper.addCSRFToken(request(Helpers.POST, uri).bodyForm(form));
  }

  /**
   * Signs in with the given password and redirection.
   *
   * @param password    the password.
   * @param redirectUrl the URL to redirect to after the sign-in.
   *
   * @return the result.
   */
  private Result signIn(final String password, final String redirectUrl) {
    return resultFrom(form("/auth/signin", Map.of("email", EMAIL, "password", password, "redirectUrl", redirectUrl)));
  }

  /**
   * Returns the single line the test wrote.
   *
   * @return the line, after checking it is the only one.
   */
  private SecurityLogLine singleLine() {
    final List<SecurityLogLine> lines = recorder.lines(source);
    Assertions.assertEquals(1, lines.size(), "one security line is written: " + lines);
    return lines.getFirst();
  }

  // *******************************************************************************************************************
  // Sign-in
  // *******************************************************************************************************************

  /** A sign-in with the right password signs in, and writes the account as identity. */
  @Test
  @DisplayName("a sign-in writes AUTH_SIGNIN_SUCCESS")
  void testSignInSuccess() {
    final Result result = signIn(PASSWORD, "/storage");

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
    Assertions.assertEquals(Optional.of("/storage"), result.redirectLocation());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_SIGNIN_SUCCESS, line.code());
    Assertions.assertEquals(Optional.of(SecurityLogger.identity(account)), line.attribute(SecurityLogKey.IDENTITY));
  }

  /** A redirection to another site after the sign-in is replaced by the index page (no open redirect). */
  @Test
  @DisplayName("a sign-in never redirects to another site")
  void testSignInOpenRedirect() {
    for (final String url : List.of("https://evil.example.org/", "//evil.example.org/", "/\\evil.example.org/")) {
      final Result result = signIn(PASSWORD, url);

      Assertions.assertEquals(Optional.of("/"), result.redirectLocation(), url + " is not followed");
    }
  }

  /** A wrong password is refused with the common message, and written with the account and its reason. */
  @Test
  @DisplayName("a wrong password writes AUTH_SIGNIN_FAIL")
  void testSignInWrongPassword() {
    final Result result = signIn("not the password", "/");

    Assertions.assertEquals(Http.Status.BAD_REQUEST, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_SIGNIN_FAIL, line.code());
    Assertions.assertEquals(Optional.of("wrong_password"), line.attribute(SecurityLogKey.REASON));
    Assertions.assertEquals(Optional.of(SecurityLogger.identity(account)), line.attribute(SecurityLogKey.IDENTITY));
  }

  /** An unknown address is refused, and written with the client address as identity, never the e-mail address. */
  @Test
  @DisplayName("an unknown account writes AUTH_SIGNIN_FAIL")
  void testSignInUnknownAccount() {
    final Result result = resultFrom(form("/auth/signin", Map.of("email", "nobody@example.org", "password", PASSWORD,
                                                                 "redirectUrl", "/")));

    Assertions.assertEquals(Http.Status.BAD_REQUEST, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(Optional.of("unknown_account"), line.attribute(SecurityLogKey.REASON));
    Assertions.assertEquals(Optional.of(source), line.attribute(SecurityLogKey.IDENTITY));
    Assertions.assertFalse(line.format().contains("@"), "no e-mail address is written");
  }

  /** A locked account is refused, even with the right password. */
  @Test
  @DisplayName("a locked account is refused and writes AUTH_SIGNIN_LOCKED")
  void testSignInLocked() {
    accountsRepository.persist(account.setLocked(true));

    final Result result = signIn(PASSWORD, "/");

    Assertions.assertEquals(Http.Status.BAD_REQUEST, result.status());
    Assertions.assertTrue(result.session() == null || result.session().get(SESSION_ACCOUNT_KEY).isEmpty(),
                          "no session is opened");
    Assertions.assertEquals(SecurityEventCode.AUTH_SIGNIN_LOCKED, singleLine().code());
  }

  // *******************************************************************************************************************
  // Session and access
  // *******************************************************************************************************************

  /** A sign-out, a POST carrying its CSRF token, writes the account that signed out and empties the session. */
  @Test
  @DisplayName("a sign-out writes AUTH_SIGNOUT")
  void testSignOut() {
    final Result result = resultFrom(form("/auth/signout", Map.of())
                                         .session(SESSION_ACCOUNT_KEY, account.getId().toString()));

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
    Assertions.assertTrue(result.session() == null || result.session().get(SESSION_ACCOUNT_KEY).isEmpty(),
                          "the session is emptied");
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_SIGNOUT, line.code());
    Assertions.assertEquals(Optional.of(SecurityLogger.identity(account)), line.attribute(SecurityLogKey.IDENTITY));
  }

  /** A sign-out by {@code GET} (which another site could trigger with a link or an image) is not routed. */
  @Test
  @DisplayName("a sign-out by GET is not routed")
  void testSignOutByGetIsNotRouted() {
    final Result result = resultFrom(request(Helpers.GET, "/auth/signout")
                                         .session(SESSION_ACCOUNT_KEY, account.getId().toString()));

    Assertions.assertEquals(Http.Status.NOT_FOUND, result.status());
  }

  /** The session of an account locked since it signed in is revoked at its next secured request. */
  @Test
  @DisplayName("the session of a locked account is revoked")
  void testSessionOfLockedAccountIsRevoked() {
    accountsRepository.persist(account.setLocked(true));
    final Result result = resultFrom(request(Helpers.GET, "/account/settings")
                                         .session(SESSION_ACCOUNT_KEY, account.getId().toString()));

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
    Assertions.assertTrue(result.session() == null || result.session().get(SESSION_ACCOUNT_KEY).isEmpty(),
                          "the session is emptied");
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_SESSION_REVOKED, line.code());
    Assertions.assertEquals(Optional.of("locked"), line.attribute(SecurityLogKey.REASON));
    Assertions.assertEquals(Optional.of(SecurityLogger.identity(account)), line.attribute(SecurityLogKey.IDENTITY));
  }

  /** The session of an account that no longer exists is revoked at its next secured request. */
  @Test
  @DisplayName("the session of a deleted account is revoked")
  void testSessionOfDeletedAccountIsRevoked() {
    final String deletedId = String.valueOf(Long.MAX_VALUE);
    final Result result = resultFrom(request(Helpers.GET, "/account/settings")
                                         .session(SESSION_ACCOUNT_KEY, deletedId));

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_SESSION_REVOKED, line.code());
    Assertions.assertEquals(Optional.of("unknown_account"), line.attribute(SecurityLogKey.REASON));
  }

  /**
   * After too many failed sign-ins from the client address of the test, even the right password is refused with
   * {@code 429 Too Many Requests}, before the credentials are checked, and the refusal is written.
   */
  @Test
  @DisplayName("too many failed sign-ins write AUTH_SIGNIN_THROTTLED")
  void testSignInThrottled() {
    for (int i = 0; i < SignInThrottle.MAX_FAILURES; i++) {
      Assertions.assertEquals(Http.Status.BAD_REQUEST, signIn("wrong-" + PASSWORD, "/").status());
    }

    final Result result = signIn(PASSWORD, "/");

    Assertions.assertEquals(Http.Status.TOO_MANY_REQUESTS, result.status());
    Assertions.assertTrue(result.session() == null || result.session().get(SESSION_ACCOUNT_KEY).isEmpty(),
                          "no session is opened");
    final List<SecurityLogLine> lines = recorder.lines(source);
    Assertions.assertEquals(SecurityEventCode.AUTH_SIGNIN_THROTTLED, lines.getLast().code());
  }

  /** A secured page without session redirects to the sign-in page, and writes the path. */
  @Test
  @DisplayName("an unauthenticated access writes AUTH_UNAUTHENTICATED")
  void testUnauthenticated() {
    final Result result = resultFrom(request(Helpers.GET, "/account/settings"));

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.AUTH_UNAUTHENTICATED, line.code());
    Assertions.assertEquals(Optional.of("/account/settings"), line.attribute(SecurityLogKey.PATH));
  }

  /** The administrator sign-up is closed once an active administrator exists (the fixtures have one). */
  @Test
  @DisplayName("the administrator sign-up is refused and writes AUTH_ADMIN_SIGNUP_DENIED")
  void testAdminSignUpDenied() {
    final Result page = resultFrom(request(Helpers.GET, "/auth/admin/signup"));
    final Result submission = resultFrom(form("/auth/admin/signup", Map.of("firstname", "Mallory",
                                                                          "lastname", "Intruder",
                                                                          "email", "mallory@example.org",
                                                                          "password", NEW_PASSWORD,
                                                                          "passwordRepetition", NEW_PASSWORD)));

    Assertions.assertEquals(Http.Status.FORBIDDEN, page.status());
    Assertions.assertEquals(Http.Status.FORBIDDEN, submission.status());
    Assertions.assertTrue(accountsRepository.findByEmail("mallory@example.org").isEmpty(), "no account is created");
    Assertions.assertEquals(List.of(SecurityEventCode.AUTHZ_FORBIDDEN, SecurityEventCode.AUTH_ADMIN_SIGNUP_DENIED,
                                    SecurityEventCode.AUTHZ_FORBIDDEN), recorder.codes(source));
  }

  /**
   * A form submitted by a browser (it carries a cookie: Play checks the token of the requests carrying one, those a
   * cross-site page can make a browser send) without its CSRF token is refused, and written at the level ERROR.
   */
  @Test
  @DisplayName("a request without CSRF token writes CSRF_REJECTED")
  void testCsrfRejected() {
    final Result result = resultFrom(request(Helpers.POST, "/auth/signin")
                                         .header(Http.HeaderNames.COOKIE, "PLAY_LANG=en")
                                         .bodyForm(Map.of("email", EMAIL, "password", PASSWORD)));

    Assertions.assertEquals(Http.Status.FORBIDDEN, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.CSRF_REJECTED, line.code());
    Assertions.assertEquals(Optional.of("POST"), line.attribute(SecurityLogKey.METHOD));
  }

  // *******************************************************************************************************************
  // Account
  // *******************************************************************************************************************

  /** A change of password is written when it succeeds, and when its form is refused (wrong current password). */
  @Test
  @DisplayName("a change of password writes ACCOUNT_PASSWORD_CHANGED or ACCOUNT_PASSWORD_CHANGE_FAIL")
  void testPasswordChange() {
    final String id = account.getId().toString();
    final Result refused = resultFrom(form("/account/settings/credentials", Map.of(
        "idAccount", id, "currentPassword", "not the password",
        "newPassword", NEW_PASSWORD, "newPasswordRepeated", NEW_PASSWORD)).session(SESSION_ACCOUNT_KEY, id));
    final Result changed = resultFrom(form("/account/settings/credentials", Map.of(
        "idAccount", id, "currentPassword", PASSWORD,
        "newPassword", NEW_PASSWORD, "newPasswordRepeated", NEW_PASSWORD)).session(SESSION_ACCOUNT_KEY, id));

    Assertions.assertEquals(Http.Status.BAD_REQUEST, refused.status());
    Assertions.assertEquals(Http.Status.OK, changed.status());
    Assertions.assertEquals(List.of(SecurityEventCode.ACCOUNT_PASSWORD_CHANGE_FAIL,
                                    SecurityEventCode.ACCOUNT_PASSWORD_CHANGED), recorder.codes(source));
    Assertions.assertFalse(recorder.lines(source).toString().contains(NEW_PASSWORD), "no password is written");
  }

  /** A change of e-mail address is written, without the address itself. */
  @Test
  @DisplayName("a change of e-mail address writes ACCOUNT_EMAIL_CHANGED")
  void testEmailChange() {
    final String id = account.getId().toString();
    final Result result = resultFrom(form("/account/settings/email", Map.of("idAccount", id, "email", NEW_EMAIL))
                                         .session(SESSION_ACCOUNT_KEY, id));

    Assertions.assertEquals(Http.Status.OK, result.status());
    final SecurityLogLine line = singleLine();
    Assertions.assertEquals(SecurityEventCode.ACCOUNT_EMAIL_CHANGED, line.code());
    Assertions.assertFalse(line.format().contains("@"), "no e-mail address is written");
  }

  /** Setting and deleting the tokens of a service are written with the service, never with the token. */
  @Test
  @DisplayName("a change of tokens writes ACCOUNT_TOKENS_UPDATED and ACCOUNT_TOKENS_DELETED")
  void testTokens() {
    final String id = account.getId().toString();
    final String token = "a-secret-rebrickable-key";
    final Result updated = resultFrom(form("/account/settings/rebrickable", Map.of("key", token))
                                          .session(SESSION_ACCOUNT_KEY, id));
    final Result deleted = resultFrom(CSRFTokenHelper.addCSRFToken(request(Helpers.DELETE,
                                                                           "/account/settings/rebrickable"))
                                          .session(SESSION_ACCOUNT_KEY, id));

    Assertions.assertEquals(Http.Status.OK, updated.status());
    Assertions.assertEquals(Http.Status.OK, deleted.status());
    final List<SecurityLogLine> lines = recorder.lines(source);
    Assertions.assertEquals(List.of(SecurityEventCode.ACCOUNT_TOKENS_UPDATED, SecurityEventCode.ACCOUNT_TOKENS_DELETED),
                            lines.stream().map(SecurityLogLine::code).toList());
    lines.forEach(line -> Assertions.assertEquals(Optional.of("rebrickable"), line.attribute(SecurityLogKey.SERVICE)));
    Assertions.assertFalse(lines.toString().contains(token), "no token is written");
  }

}
