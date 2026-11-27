package controllers;

import play.i18n.MessagesApi;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;

import javax.inject.Inject;

/** The {@code PublicController} serves the pages reachable without being signed in, such as the credits. */
public final class PublicController extends Controller {

  /** The injected {@link MessagesApi} instance. */
  private final MessagesApi messagesApi;

  /** The {@link views.html.credits} template, laid out by {@link views.html.templates.lite}. */
  private final views.html.credits creditsView;

  /**
   * Creates a new instance of {@link PublicController} by injecting the necessary parameters.
   *
   * @param messagesApi the {@link MessagesApi} instance.
   * @param creditsView the {@link views.html.credits} template.
   */
  @Inject
  public PublicController(final MessagesApi messagesApi, final views.html.credits creditsView) {
    this.messagesApi = messagesApi;
    this.creditsView = creditsView;
  }

  /**
   * Display the <em>credits</em> page.
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.credits} page.
   */
  public Result credits(final Http.Request request) {
    return ok(creditsView.render(request, messagesApi.preferred(request)));
  }

}
