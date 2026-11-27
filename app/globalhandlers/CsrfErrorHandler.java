package globalhandlers;

import play.filters.csrf.CSRFErrorHandler;
import play.http.HttpErrorHandler;
import play.mvc.Http;
import play.mvc.Result;
import services.security.SecurityEventCode;
import services.security.SecurityLogLevel;
import services.security.SecurityLogger;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.CompletionStage;

/**
 * {@code CsrfErrorHandler} handles the requests rejected by the CSRF filter of Play (a state-changing request without a
 * valid token, {@code play.filters.csrf.errorHandler} of {@code conf/application.conf}): it writes the rejection in the
 * security log, then answers as Play does by default, through the {@link HttpErrorHandler} of the application
 * ({@code 403 Forbidden}). The message of the filter is free text: it is not logged.
 */
@Singleton
public final class CsrfErrorHandler implements CSRFErrorHandler {

  /** The {@link HttpErrorHandler} of the application, which renders the answer. */
  private final HttpErrorHandler httpErrorHandler;

  /** The {@link SecurityLogger}, writing the rejection. */
  private final SecurityLogger securityLogger;

  /**
   * Creates a new {@link CsrfErrorHandler} by injecting the necessary parameters.
   *
   * @param httpErrorHandler the {@link HttpErrorHandler} of the application.
   * @param securityLogger   the {@link SecurityLogger}.
   */
  @Inject
  public CsrfErrorHandler(final HttpErrorHandler httpErrorHandler, final SecurityLogger securityLogger) {
    this.httpErrorHandler = httpErrorHandler;
    this.securityLogger = securityLogger;
  }

  /**
   * Writes the rejection in the security log, at the level {@link SecurityLogLevel#ERROR} (a legitimate browser always
   * sends the token), and answers {@code 403 Forbidden}.
   *
   * @param request the rejected request.
   * @param message the message of the CSRF filter, not logged.
   *
   * @return the answer of the {@link HttpErrorHandler}.
   */
  @Override
  public CompletionStage<Result> handle(final Http.RequestHeader request, final String message) {
    securityLogger.event().code(SecurityEventCode.CSRF_REJECTED).level(SecurityLogLevel.ERROR).request(request).emit();
    return httpErrorHandler.onClientError(request, Http.Status.FORBIDDEN, message);
  }

}
