package controllers.settings;

import controllers.auth.SignedInAuthenticator;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Security;

/**
 * The {@code SettingsController} will serve the settings pages (BrickLink, colors, catalog items...). <strong>Not
 * implemented yet</strong>: every entry point answers {@code 501 Not Implemented}. Every page requires a signed-in
 * account.
 */
@Security.Authenticated(SignedInAuthenticator.class)
public final class SettingsController extends Controller {

  /**
   * Display the settings page of the BrickLink settings (API tokens). Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result bricklink() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the colors. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result colors() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the categories of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result categories() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the parts of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result parts() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the sets of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result sets() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the minifigures of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result miniFigures() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the gear items (merchandise) of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result gears() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Display the settings page of the elements (a part in a given color) of the catalog. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result elements() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }
}
