package controllers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

/**
 * Functional tests of the {@link PublicController}, the requests being routed through the shared Play application
 * started by the JUnit extension (see {@link J5WithApplication}). The application needs the PostgreSQL database of the
 * test configuration, loaded with the fixtures (an active administrator), so that it is not in maintenance mode.
 */
@DisplayName("PublicController")
class PublicControllerTest extends J5WithApplication {

  /** The URI of the credits page. */
  private static final String CREDITS_URI = "/credits";

  /**
   * An anonymous {@code GET /credits} answers {@code 200 OK} with the credits page, laid out by the {@code lite}
   * template, its title and section headers taken from the message files, and jOOQ listed with its licence.
   */
  @Test
  @DisplayName("GET /credits renders the credits in the lite layout")
  void testCredits() {
    final Http.RequestBuilder request = new Http.RequestBuilder()
        .method(Helpers.GET)
        .uri(CREDITS_URI);

    final Result result = resultFrom(request);
    final String content = Helpers.contentAsString(result);

    Assertions.assertEquals(Http.Status.OK, result.status());
    Assertions.assertTrue(content.contains("<main class=\"lite\">"), "the page is laid out by the lite template");
    Assertions.assertTrue(content.contains(": Credits</title>"), "the title comes from credits.title");
    Assertions.assertTrue(content.contains(">Server</h2>"), "the section headers come from the message files");
    Assertions.assertTrue(content.contains("<a href=\"https://www.jooq.org\" rel=\"noopener noreferrer\">jOOQ</a>"),
                          "jOOQ links to its site");
    Assertions.assertTrue(content.contains("Apache License 2.0"), "the licences are given");
  }

}
