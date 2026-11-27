package controllers.auth;

import controllers.routes;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Security;
import services.security.SecurityEventCode;
import services.security.SecurityLogLevel;
import services.security.SecurityLogger;

import javax.inject.Inject;

/**
 * The {@code SecuredAuth} {@link Controller} handle everything related to the authentication in the App that needs an
 * existing session.
 */
@Security.Authenticated(SignedInAuthenticator.class)
public final class SecuredAuth extends Controller {

  /** The injected {@link SessionHelper}, giving the account of the session. */
  private final SessionHelper sessionHelper;

  /** The injected {@link SecurityLogger}, writing the sign-out in the security log. */
  private final SecurityLogger securityLogger;

  /**
   * Creates a new {@link SecuredAuth} controller by injecting the parameters.
   *
   * @param sessionHelper  the {@link SessionHelper} instance.
   * @param securityLogger the {@link SecurityLogger} instance.
   */
  @Inject
  public SecuredAuth(final SessionHelper sessionHelper, final SecurityLogger securityLogger) {
    this.sessionHelper = sessionHelper;
    this.securityLogger = securityLogger;
  }

  /**
   * Signs the account of the session out: the sign-out is written in the security log, and the session is emptied.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the redirection to the index page with an empty session.
   */
  public Result signOut(final Http.Request request) {
    final SecurityLogger.Event event = securityLogger.event().code(SecurityEventCode.AUTH_SIGNOUT)
                                                     .level(SecurityLogLevel.INFO).request(request);
    sessionHelper.retrieveAccount(request).ifPresent(event::account);
    event.emit();
    return redirect(routes.GlobalController.index()).withNewSession();
  }

}
