package controllers;

import controllers.auth.SignedInAuthenticator;
import play.mvc.Controller;
import play.mvc.Result;
import play.mvc.Security;

/**
 * The {@code BrickLinkController} will handle the exchanges with the BrickLink API: the callback of BrickLink and the
 * synchronization of the catalog, of the inventory and of the orders. <strong>Not implemented yet</strong>: every
 * entry point answers {@code 200 OK} with an empty body and does nothing. The synchronizations require a signed-in
 * account; the callback, called by BrickLink, does not.
 */
public final class BrickLinkController extends Controller {

  /**
   * Entry point called by BrickLink (push notifications). Not implemented yet.
   *
   * @return an empty {@code 200 OK} result.
   */
  public Result callback() {
    return ok();
  }

  /**
   * Synchronizes the local catalog with the BrickLink one. Not implemented yet.
   *
   * @return an empty {@code 200 OK} result.
   */
  @Security.Authenticated(SignedInAuthenticator.class)
  public Result syncCatalog() {
    return ok();
  }

  /**
   * Synchronizes the local inventory with the BrickLink store inventory. Not implemented yet.
   *
   * @return an empty {@code 200 OK} result.
   */
  @Security.Authenticated(SignedInAuthenticator.class)
  public Result syncInventory() {
    return ok();
  }

  /**
   * Synchronizes the orders received on BrickLink. Not implemented yet.
   *
   * @return an empty {@code 200 OK} result.
   */
  @Security.Authenticated(SignedInAuthenticator.class)
  public Result syncOrders() {
    return ok();
  }
}
