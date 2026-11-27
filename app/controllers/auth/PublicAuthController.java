package controllers.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;
import controllers.ErrorsController;
import models.Account;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.MessagesApi;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositories.AccountsRepository;
import services.security.SecurityEventCode;
import services.security.SecurityLogKey;
import services.security.SecurityLogLevel;
import services.security.SecurityLogger;
import services.security.SignInThrottle;

import javax.inject.Inject;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * The {@code PublicAuth} {@link Controller} handle everything related to the authentication in the App that doesn't
 * need an existing session. It also handles the various sign-up processes.
 */
public final class PublicAuthController extends Controller {

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************
  /** The injected {@link MessagesApi}. */
  private final MessagesApi messagesApi;
  /** The injected {@link FormFactory}. */
  private final FormFactory formFactory;
  /** The injected {@link SessionHelper} instance. */
  private final SessionHelper sessionHelper;
  /** The injected {@link AccountsRepository} instance. */
  private final AccountsRepository accountsRepository;
  /** The injected {@link SecurityLogger}, writing the security events of the authentication. */
  private final SecurityLogger securityLogger;
  /** The injected {@link ErrorsController}, rendering the forbidden page. */
  private final ErrorsController errorsController;
  /** The injected {@link SignInThrottle}, refusing the sign-ins after too many failures. */
  private final SignInThrottle signInThrottle;

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The message key of the refused sign-in, the same whatever the cause, so that it reveals nothing. */
  private static final String BAD_CREDENTIALS_MESSAGE = "auth.signIn.error.badCredentials";
  /** The message key of the sign-in refused after too many failures. */
  private static final String THROTTLED_MESSAGE = "auth.signIn.error.throttled";
  /** The reason of a sign-in refused for an unknown e-mail address. */
  private static final String UNKNOWN_ACCOUNT = "unknown_account";
  /** The reason of a sign-in refused for a wrong password. */
  private static final String WRONG_PASSWORD = "wrong_password";

  // *******************************************************************************************************************
  // Injected Templates
  // *******************************************************************************************************************

  /** The {@link views.html.index} template. */
  private final views.html.auth.signIn signIn;
  /** The {@link views.html.auth.adminSignUp} template. */
  private final views.html.auth.adminSignUp adminSignUp;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new {@link PublicAuthController} controller by injecting the parameters.
   *
   * @param messagesApi the {@link MessagesApi} instance.
   * @param formFactory the {@link FormFactory} instance.
   * @param sessionHelper the {@link SessionHelper} instance.
   * @param signIn the {@link views.html.auth.signIn} template.
   * @param adminSignUp the {@link views.html.auth.adminSignUp} template.
   * @param accountsRepository the {@link AccountsRepository} instance.
   * @param securityLogger the {@link SecurityLogger} instance.
   * @param errorsController the {@link ErrorsController} instance.
   * @param signInThrottle the {@link SignInThrottle} instance.
   */
  @Inject
  @SuppressWarnings("java:S107")
  public PublicAuthController(final MessagesApi messagesApi, final FormFactory formFactory,
                              final AccountsRepository accountsRepository,
                              final SessionHelper sessionHelper, final views.html.auth.signIn signIn,
                              final views.html.auth.adminSignUp adminSignUp, final SecurityLogger securityLogger,
                              final ErrorsController errorsController, final SignInThrottle signInThrottle) {
    this.signInThrottle = signInThrottle;
    this.securityLogger = securityLogger;
    this.errorsController = errorsController;
    this.messagesApi = messagesApi;
    this.formFactory = formFactory;
    this.sessionHelper = sessionHelper;
    this.signIn = signIn;
    this.adminSignUp = adminSignUp;
    this.accountsRepository = accountsRepository;
  }

  // *******************************************************************************************************************
  // Sign In Matters
  // *******************************************************************************************************************

  /**
   * Returns the {@link views.html.auth.signIn} view to the user.
   *
   * @param request the {@link Http.Request}.
   * @param redirectUrl the redirect URL.
   *
   * @return the {@link views.html.auth.signIn} view, encapsulate into a {@link Result} instance.
   */
  public Result signIn(final Http.Request request, final String redirectUrl) {
    Form<SignInForm> form = formFactory.form(SignInForm.class);
    Optional<String> url = Optional.ofNullable(redirectUrl);
    if (url.isPresent() && !url.get().isBlank()) {
      var signInForm = new SignInForm();
      signInForm.setRedirectUrl(url.get());
      form = form.fill(signInForm);
    }
    return ok(signIn.render(form, messagesApi.preferred(request), request));
  }

  /**
   * Performs the sign in, using the form values retrieved into the request. The view encapsulated into the
   * {@link Result} instance depends on the data validation:
   * <ul>
   *   <li>a <em>bad request</em> {@link Result} if the form contains errors or on wrong credentials;</li>
   *   <li>a <em>too many requests</em> {@link Result}, before the credentials are checked, after too many failed
   *   sign-ins of the account or from the client address ({@link SignInThrottle});</li>
   *   <li>the redirection to the index page if the authentication succeeded.</li>
   * </ul>
   * <p><strong>Note:</strong> this methods returns a {@link CompletionStage} due to the database connection to
   * validate the credentials.</p>
   *
   * @param request the {@link Http.Request}.
   *
   * @return see the description.
   */
  public CompletionStage<Result> doSignIn(final Http.Request request) {

    final Form<SignInForm> form = formFactory.form(SignInForm.class).bindFromRequest(request);
    if (form.hasErrors()) {
      return CompletableFuture.completedStage(badRequest(signIn.render(form, messagesApi.preferred(request), request)));
    }

    final String email = form.get().getEmail();
    if (signInThrottle.isThrottled(email, request.remoteAddress())) {
      securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_THROTTLED).level(SecurityLogLevel.WARN)
                    .request(request).emit();
      return CompletableFuture.completedStage(
          status(Http.Status.TOO_MANY_REQUESTS, signIn.render(form.withGlobalError(THROTTLED_MESSAGE),
                                                  messagesApi.preferred(request), request)));
    }

    final Optional<Account> optionalAccount = accountsRepository.findByEmail(email);
    if (optionalAccount.isEmpty()) {
      signInThrottle.recordFailure(email, request.remoteAddress());
      securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_FAIL).level(SecurityLogLevel.WARN).request(request)
                    .attribute(SecurityLogKey.REASON, UNKNOWN_ACCOUNT).emit();
      return CompletableFuture.completedStage(refusedSignIn(form, request));
    }

    final Account account = optionalAccount.get();
    final boolean passVerified = BCrypt.verifyer().verify(form.get().getPassword().getBytes(),
                                                          account.getPassword().getBytes()).verified;
    if (!passVerified) {
      signInThrottle.recordFailure(email, request.remoteAddress());
      securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_FAIL).level(SecurityLogLevel.WARN).request(request)
                    .account(account).attribute(SecurityLogKey.REASON, WRONG_PASSWORD).emit();
      return CompletableFuture.completedStage(refusedSignIn(form, request));
    }

    if (account.isLocked()) {
      securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_LOCKED).level(SecurityLogLevel.WARN).request(request)
                    .account(account).emit();
      return CompletableFuture.completedStage(refusedSignIn(form, request));
    }

    signInThrottle.recordSuccess(email);
    securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_SUCCESS).level(SecurityLogLevel.INFO).request(request)
                  .account(account).emit();
    final Result result = isLocalPath(form.get().getRedirectUrl()) ?
                              redirect(form.get().getRedirectUrl()) :
                              redirect(controllers.routes.GlobalController.index());
    return CompletableFuture.completedStage(result.withSession(sessionHelper.withAccount(account, request)));
  }

  /**
   * Renders the sign-in page again, with the same message whatever the cause of the refusal: an unknown address, a
   * wrong password and a locked account cannot be told apart.
   *
   * @param form    the submitted form.
   * @param request the {@link Http.Request}.
   *
   * @return the <em>bad request</em> {@link Result}.
   */
  private Result refusedSignIn(final Form<SignInForm> form, final Http.Request request) {
    return badRequest(signIn.render(form.withGlobalError(BAD_CREDENTIALS_MESSAGE),
                                    messagesApi.preferred(request),
                                    request));
  }

  /**
   * Tells whether the URL to redirect to after the sign-in is a path of this application. Anything else (an absolute
   * URL, or a protocol-relative one such as {@code //host} or {@code /\host}) would let a crafted link send the
   * account, once signed in, to another site (open redirect).
   *
   * @param url the URL given with the sign-in form, possibly {@code null}.
   *
   * @return {@code true} if {@code url} is a local absolute path.
   */
  static boolean isLocalPath(final String url) {
    return url != null && url.startsWith("/") && !url.startsWith("//") && !url.startsWith("/\\");
  }

  // *******************************************************************************************************************
  // Administrator Sign Up Matters
  // *******************************************************************************************************************

  /**
   * Returns the {@link views.html.auth.adminSignUp} view to the user, or the forbidden page once an active
   * administrator exists.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.auth.adminSignUp} view, encapsulate into a {@link Result} instance.
   */
  public Result adminSignUp(final Http.Request request) {
    if (accountsRepository.hasActiveAdministrator()) {
      return errorsController.forbidden(request);
    }
    return ok(adminSignUp.render(formFactory.form(AdminSignUpForm.class),
                                 request,
                                 messagesApi.preferred(request)));
  }

  /**
   * Performs the administrator sign up, using the form values retrieved into the request. It is only open while the
   * application has no active administrator (the maintenance mode lets it through for that purpose): otherwise the
   * request is refused with the forbidden page. The view encapsulated into the {@link Result} instance depends on the
   * data validation:
   * <ul>
   *   <li>the <em>forbidden</em> page if an active administrator exists already;</li>
   *   <li>a <em>bad request</em> {@link Result} if the form contains errors;</li>
   *   <li>the redirection to the sign-in page once the administrator is created.</li>
   * </ul>
   *
   * @param request the {@link Http.Request}.
   *
   * @return see the description.
   */
  public Result doAdminSignUp(final Http.Request request) {
    if (accountsRepository.hasActiveAdministrator()) {
      securityLogger.event().code(SecurityEventCode.AUTH_ADMIN_SIGNUP_DENIED).level(SecurityLogLevel.WARN)
                    .request(request).emit();
      return errorsController.forbidden(request);
    }

    final Form<AdminSignUpForm> form = formFactory.form(AdminSignUpForm.class).bindFromRequest(request);
    if (form.hasErrors()) {
      return badRequest(adminSignUp.render(form,
                                           request,
                                           messagesApi.preferred(request)));
    }

    final Account account = newAdministrator(form.get());
    accountsRepository.persist(account);
    securityLogger.event().code(SecurityEventCode.AUTH_ADMIN_SIGNUP).level(SecurityLogLevel.INFO).request(request)
                  .account(account).emit();
    return redirect(routes.PublicAuthController.signIn(null));
  }

  /**
   * Creates the account of the administrator sign-up: an administrator with the names and e-mail address of the form,
   * and its password hashed with bcrypt ({@link Account#setClearPassword(String)}), never stored in clear.
   *
   * @param form the validated {@link AdminSignUpForm}.
   *
   * @return the new {@link Account}, not persisted.
   */
  static Account newAdministrator(final AdminSignUpForm form) {
    return new Account(form.getFirstname(), form.getLastname(), form.getEmail(), null, true)
        .setClearPassword(form.getPassword());
  }

}
