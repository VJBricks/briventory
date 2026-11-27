package controllers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.test.Helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests of the guards of {@link GlobalController} and {@link MiniFiguresController} when the request names no account:
 * the authenticator lets no such request through, but the controllers check the account themselves. Their actions are
 * called directly, without session, on the controllers of the shared Play application ({@link J5WithApplication}).
 */
@DisplayName("Pages without account")
class UnknownAccountTest extends J5WithApplication {

  /** @return a request without session, carrying a CSRF token as the layouts need. */
  private static Http.Request anonymous() {
    return CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest()).build();
  }

  /** The index page, without account, answers the forbidden page. */
  @Test
  void indexWithoutAccount() {
    assertEquals(Http.Status.FORBIDDEN, instanceOf(GlobalController.class).index(anonymous()).status());
  }

  /** The minifigures page, without account, answers a bad request. */
  @Test
  void miniFiguresWithoutAccount() {
    assertEquals(Http.Status.BAD_REQUEST, instanceOf(MiniFiguresController.class).index(anonymous()).status());
  }

}
