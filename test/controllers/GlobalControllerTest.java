package controllers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

/**
 * Functional tests of the {@link GlobalController}, the requests being routed through the shared Play application
 * started by the JUnit extension (see {@link J5WithApplication}). The application needs the PostgreSQL database of the
 * test configuration to be running.
 */
class GlobalControllerTest extends J5WithApplication {

  /**
   * An anonymous {@code GET /} is redirected with a {@code 303 See Other}, the index page requiring a signed-in
   * account.
   */
  @Test
  void testIndex() {
    Http.RequestBuilder request = new Http.RequestBuilder()
        .method(Helpers.GET)
        .uri("/");

    Result result = resultFrom(request);
    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
  }

}
