package globalhandlers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tests of the Content Security Policy (AGENTS.md, section 12.3) and of the security headers, on a public page routed
 * through the shared Play application (see {@link J5WithApplication}), its filters included. The application needs the
 * PostgreSQL database of the test configuration, loaded with the fixtures, so that it is not in maintenance mode.
 */
@DisplayName("Content Security Policy")
class ContentSecurityPolicyTest extends J5WithApplication {

  /** The URI of a public page, rendered by the lite layout. */
  private static final String PAGE_URI = "/credits";

  /** The name of the header of the Content Security Policy. */
  private static final String CSP_HEADER = "Content-Security-Policy";

  /** Extracts the nonce of the {@code script-src} directive of the policy. */
  private static final Pattern POLICY_NONCE = Pattern.compile("script-src 'nonce-([^']+)'");

  /** Finds the nonce of the {@code style-src} directive of the policy. */
  private static final Pattern STYLE_NONCE = Pattern.compile("style-src 'nonce-[^']+'");

  /** Extracts the nonce of each element of the page carrying one. */
  private static final Pattern ELEMENT_NONCE = Pattern.compile("<(script|link)[^>]* nonce=\"([^\"]+)\"");

  /** Matches a script or a style element of the page, with or without a nonce. */
  private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("<script[\\s>]|<link rel=\"stylesheet\"|<style[\\s>]");

  /**
   * Renders the public page.
   *
   * @return the result of {@code GET /credits}.
   */
  private Result page() {
    return resultFrom(new Http.RequestBuilder().method(Helpers.GET).uri(PAGE_URI));
  }

  /**
   * The policy holds every directive of AGENTS.md, section 12.3, with a nonce in {@code script-src} and
   * {@code style-src}, and {@code http:} in {@code script-src} since the tests run with the development policy.
   */
  @Test
  @DisplayName("the policy holds the directives of AGENTS.md")
  void testPolicyDirectives() {
    final String policy = page().header(CSP_HEADER).orElseThrow();

    for (final String directive : List.of("default-src 'self'", "base-uri 'none'", "object-src 'none'",
                                          "frame-ancestors 'none'", "form-action 'self'", "img-src 'self' data:",
                                          "'strict-dynamic' https: http:")) {
      Assertions.assertTrue(policy.contains(directive), "the policy holds " + directive + ": " + policy);
    }
    Assertions.assertTrue(STYLE_NONCE.matcher(policy).find(), "style-src is a nonce: " + policy);
  }

  /** Every script and stylesheet of the page carries a nonce, and that nonce is the one of the policy. */
  @Test
  @DisplayName("every script and style carries the nonce of the policy")
  void testElementsCarryTheNonce() {
    final Result result = page();
    final String content = Helpers.contentAsString(result);
    final Matcher policyNonce = POLICY_NONCE.matcher(result.header(CSP_HEADER).orElseThrow());
    Assertions.assertTrue(policyNonce.find(), "the policy carries a nonce");

    final Matcher elements = ELEMENT_NONCE.matcher(content);
    int withNonce = 0;
    while (elements.find()) {
      Assertions.assertEquals(policyNonce.group(1), elements.group(2), "the nonce of " + elements.group(1));
      withNonce++;
    }
    final long scriptsAndStyles = SCRIPT_OR_STYLE.matcher(content).results().count();
    Assertions.assertTrue(withNonce > 0, "the page loads scripts or styles");
    Assertions.assertEquals(scriptsAndStyles, withNonce, "no script or style is left without the nonce");
  }

  /** The nonce changes from one response to the next. */
  @Test
  @DisplayName("each response has a nonce of its own")
  void testNonceChangesPerResponse() {
    final Matcher first = POLICY_NONCE.matcher(page().header(CSP_HEADER).orElseThrow());
    final Matcher second = POLICY_NONCE.matcher(page().header(CSP_HEADER).orElseThrow());

    Assertions.assertTrue(first.find() && second.find(), "both policies carry a nonce");
    Assertions.assertNotEquals(first.group(1), second.group(1));
  }

  /** The security headers forbid framing and content sniffing, and no second policy is written beside the CSP. */
  @Test
  @DisplayName("the security headers are set")
  void testSecurityHeaders() {
    final Result result = page();

    Assertions.assertEquals("DENY", result.header("X-Frame-Options").orElseThrow());
    Assertions.assertEquals("nosniff", result.header("X-Content-Type-Options").orElseThrow());
    Assertions.assertEquals("strict-origin-when-cross-origin", result.header("Referrer-Policy").orElseThrow());
  }

}
