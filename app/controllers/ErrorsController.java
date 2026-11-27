package controllers;

import play.i18n.MessagesApi;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;
import services.security.SecurityEventCode;
import services.security.SecurityLogLevel;
import services.security.SecurityLogger;

import javax.inject.Inject;

/**
 * The {@code ErrorsController} renders the error pages (bad request, forbidden, not found) with the HTTP status that
 * matches each of them.
 */
public final class ErrorsController extends Controller {

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************

  /** The injected {@link MessagesApi} instance. */
  private final MessagesApi messagesApi;
  /** The injected {@link SecurityLogger}, writing the forbidden accesses in the security log. */
  private final SecurityLogger securityLogger;

  // *******************************************************************************************************************
  // Injected Templates
  // *******************************************************************************************************************

  /** The {@link views.html.errors.badRequest} template. */
  private final views.html.errors.badRequest badRequestTemplate;
  /** The {@link views.html.errors.forbidden} template. */
  private final views.html.errors.forbidden forbiddenTemplate;
  /** The {@link views.html.errors.notFound} template. */
  private final views.html.errors.notFound notFoundTemplate;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link ErrorsController} by injecting the necessary parameters.
   *
   * @param messagesApi the {@link MessagesApi} instance.
   * @param badRequestTemplate the {@link views.html.errors.badRequest} template.
   * @param forbiddenTemplate the {@link views.html.errors.forbidden} template.
   * @param notFoundTemplate the {@link views.html.errors.notFound} template.
   * @param securityLogger the {@link SecurityLogger} instance.
   */
  @Inject
  public ErrorsController(final MessagesApi messagesApi, final views.html.errors.badRequest badRequestTemplate,
                          final views.html.errors.forbidden forbiddenTemplate,
                          final views.html.errors.notFound notFoundTemplate, final SecurityLogger securityLogger) {
    this.messagesApi = messagesApi;
    this.securityLogger = securityLogger;
    this.badRequestTemplate = badRequestTemplate;
    this.forbiddenTemplate = forbiddenTemplate;
    this.notFoundTemplate = notFoundTemplate;
  }

  // *******************************************************************************************************************
  // Entry points
  // *******************************************************************************************************************

  /**
   * Display the <em>bad request</em> page.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.errors.badRequest} page.
   */
  public Result badRequest(final Http.Request request) {
    return Results.status(Http.Status.BAD_REQUEST, badRequestTemplate.render(request, messagesApi.preferred(request)));
  }

  /**
   * Display the <em>forbidden</em> page, and writes the refused access in the security log.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.errors.forbidden} page.
   */
  public Result forbidden(final Http.Request request) {
    securityLogger.event().code(SecurityEventCode.AUTHZ_FORBIDDEN).level(SecurityLogLevel.WARN).request(request).emit();
    return Results.status(Http.Status.FORBIDDEN, forbiddenTemplate.render(request, messagesApi.preferred(request)));
  }

  /**
   * Display the <em>not found</em> page.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.errors.notFound} page.
   */
  public Result notFound(final Http.Request request) {
    return Results.status(Http.Status.NOT_FOUND, notFoundTemplate.render(request, messagesApi.preferred(request)));
  }

}
