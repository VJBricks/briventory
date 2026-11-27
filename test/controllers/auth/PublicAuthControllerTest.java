package controllers.auth;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

import java.util.List;
import java.util.Map;

/**
 * Functional tests of the public pages of {@link PublicAuthController}, routed through the shared Play application
 * (see {@link J5WithApplication}). They check the rendering of the sign-in page and, through it, of the layouts lite
 * and main: the styles and scripts built under assets/ are loaded, and no library of the former WebJars remains. The
 * application needs the PostgreSQL database of the test configuration, loaded with the fixtures.
 */
@DisplayName("PublicAuthController")
class PublicAuthControllerTest extends J5WithApplication {

  /** The URI of the sign-in page. */
  private static final String SIGN_IN_URI = "/auth/signin?redirectUrl=%2F";

  /**
   * Renders the sign-in page.
   *
   * @return the HTML of the page, after checking that it answered {@code 200 OK}.
   */
  private String signInPage() {
    final Result result = resultFrom(new Http.RequestBuilder().method(Helpers.GET).uri(SIGN_IN_URI));
    Assertions.assertEquals(Http.Status.OK, result.status());
    return Helpers.contentAsString(result);
  }

  /** The sign-in page is a lite page holding the sign-in form and its CSRF token. */
  @Test
  @DisplayName("GET /auth/signin renders the sign-in form in the lite layout")
  void testSignInForm() {
    final String content = signInPage();

    Assertions.assertTrue(content.contains("<main class=\"lite\">"), "the page is laid out by the lite template");
    Assertions.assertTrue(content.contains("name=\"csrfToken\""), "the form carries its CSRF token");
    Assertions.assertTrue(content.contains("name=\"password\""), "the form asks for the password");
  }

  /** The layout main loads the style and the script module built by Yarn, and nothing from the WebJars. */
  @Test
  @DisplayName("The layout loads the assets built under assets/")
  void testLayoutAssets() {
    final String content = signInPage();

    Assertions.assertTrue(content.contains("/assets/css/main.css"), "the style built by Yarn is loaded");
    Assertions.assertTrue(content.contains("<script type=\"module\" src=\"/assets/js/main.js\" nonce=\""),
                          "the script built by Yarn is loaded as a module, with the nonce of the policy");
    Assertions.assertFalse(content.contains("webjars"), "no WebJar is loaded any more");
    Assertions.assertFalse(content.contains("jquery"), "jQuery is not loaded any more");
  }

  /**
   * A sign-in whose e-mail address or password is missing from the request is refused with {@code 400 Bad Request},
   * never an internal error.
   */
  @Test
  @DisplayName("POST /auth/signin with missing fields is a bad request")
  void testSignInWithMissingFields() {
    for (final Map<String, String> fields : List.of(Map.of("password", "whatever"), Map.of("email", "a@example.org"),
                                                    Map.<String, String>of())) {
      final Result result = resultFrom(CSRFTokenHelper.addCSRFToken(
          new Http.RequestBuilder().method(Helpers.POST).uri("/auth/signin").remoteAddress("192.0.2.77")
                                   .bodyForm(fields)));
      Assertions.assertEquals(Http.Status.BAD_REQUEST, result.status(), "fields " + fields.keySet());
    }
  }

}
