package controllers.auth;

import models.Account;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Security;
import services.security.SecurityEventCode;
import services.security.SecurityLogKey;
import services.security.SecurityLogLevel;
import services.security.SecurityLogger;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Optional;

/** This class handles the authentication. */
@Singleton
public final class SignedInAuthenticator extends Security.Authenticator {

  /** The injected {@link SessionHelper} instance. */
  private final SessionHelper sessionHelper;

  /** The injected {@link SecurityLogger}, writing the unauthenticated accesses in the security log. */
  private final SecurityLogger securityLogger;

  /**
   * Creates a new instance of {@link SignedInAuthenticator} by injecting the necessary parameters.
   *
   * @param sessionHelper  the {@link SessionHelper}.
   * @param securityLogger the {@link SecurityLogger}.
   */
  @Inject
  public SignedInAuthenticator(final SessionHelper sessionHelper, final SecurityLogger securityLogger) {
    this.sessionHelper = sessionHelper;
    this.securityLogger = securityLogger;
  }

  /** The reason of a revoked session whose account is locked. */
  private static final String LOCKED = "locked";
  /** The reason of a revoked session whose account no longer exists. */
  private static final String UNKNOWN_ACCOUNT = "unknown_account";

  /**
   * Retrieves the e-mail address of the account of the session, checked at each request: an account locked or deleted
   * since it signed in has no valid session any more.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the e-mail address, or an empty {@link Optional} if the session names no account, or an account that is
   * locked or no longer exists.
   */
  @Override
  public Optional<String> getUsername(final Http.Request request) {
    return sessionHelper.retrieveAccount(request)
                        .filter(account -> !account.isLocked())
                        .map(Account::getEmail);
  }

  /**
   * Redirects the user to the sign-in page if the session is not valid, and writes the access in the security log:
   * <ul>
   *   <li>without session, {@link SecurityEventCode#AUTH_UNAUTHENTICATED} at the level {@link SecurityLogLevel#INFO}
   *   (the first visit of a signed-out user is one);</li>
   *   <li>with the session of an account locked or deleted since it signed in,
   *   {@link SecurityEventCode#AUTH_SESSION_REVOKED} at the level {@link SecurityLogLevel#WARN}, and the session is
   *   emptied.</li>
   * </ul>
   *
   * @param request the {@link Http.Request} to retrieve the session.
   *
   * @return the redirection on the sign-in page.
   */
  @Override
  public Result onUnauthorized(final Http.Request request) {
    final Result signIn = redirect(routes.PublicAuthController.signIn(request.uri()));
    if (!sessionHelper.holdsAccount(request)) {
      securityLogger.event().code(SecurityEventCode.AUTH_UNAUTHENTICATED).level(SecurityLogLevel.INFO)
                    .request(request).emit();
      return signIn;
    }
    final Optional<Account> account = sessionHelper.retrieveAccount(request);
    final SecurityLogger.Event event = securityLogger.event().code(SecurityEventCode.AUTH_SESSION_REVOKED)
                                                     .level(SecurityLogLevel.WARN).request(request)
                                                     .attribute(SecurityLogKey.REASON,
                                                                account.isPresent() ? LOCKED : UNKNOWN_ACCOUNT);
    account.ifPresent(event::account);
    event.emit();
    return signIn.withNewSession();
  }

}
