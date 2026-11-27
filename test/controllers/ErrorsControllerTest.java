package controllers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.test.Helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests of the error pages of {@link ErrorsController} that no route serves directly: the bad request and not found
 * pages, given with their status. The controller comes from the shared Play application ({@link J5WithApplication}).
 */
@DisplayName("ErrorsController")
class ErrorsControllerTest extends J5WithApplication {

  /** @return a request carrying a CSRF token, as the layouts of the pages need. */
  private static Http.Request request() {
    return CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest()).build();
  }

  /** The bad request page has the status {@code 400}. */
  @Test
  void badRequest() {
    assertEquals(Http.Status.BAD_REQUEST, instanceOf(ErrorsController.class).badRequest(request()).status());
  }

  /** The not found page has the status {@code 404}. */
  @Test
  void notFound() {
    assertEquals(Http.Status.NOT_FOUND, instanceOf(ErrorsController.class).notFound(request()).status());
  }

}
