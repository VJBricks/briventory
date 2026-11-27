package ui;

import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import jupiter.ApplicationHandler;
import jupiter.TestResources;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import repositories.AccountsRepository;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Browser tests of the base layouts and of an asynchronous card (AGENTS.md, section 8.7), run once per browser that
 * launched (see {@link BrowserHarness}).
 *
 * <p><strong>Purpose</strong>: hold in real browsers what a rendering test cannot see — the page is laid out by the
 * glass layouts, its scripts run under the Content Security Policy without any violation, and the asynchronous card
 * of the name of the account is submitted in place, by the TypeScript module, and replaced by the answer of the
 * action. <strong>Scope</strong>: {@code templates.lite}, {@code templates.signedin}, {@code accounts.nameCard},
 * {@code assets/ts/lib/async-card.ts}. <strong>Dependencies</strong>: the PostgreSQL database of the test
 * configuration with the fixtures (an active administrator, signed in as); the assets built under
 * {@code assets/build}. <strong>Assumptions</strong>: the class runs alone ({@code @Isolated}: it owns the port of the
 * test server) and holds {@link TestResources#ACCOUNTS}, since it writes the name of the administrator (unchanged).</p>
 */
@Tag("ui")
@Isolated
@ResourceLock(TestResources.ACCOUNTS)
@DisplayName("Layouts and settings (browser)")
final class LayoutAndSettingsTest {

  /** The sign-in page, after which the browser would go back to the index. */
  private static final String SIGN_IN = "/auth/signin?redirectUrl=/";

  /** The settings page of the signed-in account. */
  private static final String SETTINGS = "/account/settings";

  /** The width of a viewport wide enough for the sidebar to be a column beside the page (large breakpoint). */
  private static final int WIDE_VIEWPORT_WIDTH = 1280;

  /** The height of the wide viewport. */
  private static final int WIDE_VIEWPORT_HEIGHT = 900;

  /** The browser harness, shared by the scenarios of the class. */
  private static BrowserHarness harness;

  /** The identifier of the administrator of the fixtures, signed in as. */
  private static long administratorId;

  /** Starts the harness (or aborts the class), finds the administrator of the fixtures and warms the pages up. */
  @BeforeAll
  static void startHarness() {
    harness = BrowserHarness.start();
    administratorId = ApplicationHandler.sharedApplication().injector().instanceOf(AccountsRepository.class)
                                        .getAdministrators().getFirst().getId();
    harness.warmUp(SIGN_IN);
  }

  /** Stops the harness. */
  @AfterAll
  static void stopHarness() {
    if (harness != null) {
      harness.close();
    }
  }

  /** Closes the pages of the scenario. */
  @AfterEach
  void closePages() {
    harness.closePages();
  }

  /** @return the browsers every scenario runs in. */
  static List<String> browsers() {
    return harness == null ? List.of() : harness.browsers();
  }

  /**
   * Collects the messages of the console of a page reporting a violation of the Content Security Policy.
   *
   * @param page the page.
   *
   * @return the list the violations are added to, as they occur.
   */
  private static List<String> cspViolations(final Page page) {
    final List<String> violations = new CopyOnWriteArrayList<>();
    page.onConsoleMessage((final ConsoleMessage message) -> {
      if (message.text().contains("Content Security Policy") || message.text().contains("Content-Security-Policy")) {
        violations.add(message.text());
      }
    });
    return violations;
  }

  /**
   * The sign-in page is laid out by the lite layout (its glass panel is visible), its form is shown, and loading it
   * reports no violation of the Content Security Policy.
   *
   * @param browserName the browser.
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("browsers")
  @DisplayName("the sign-in page renders in the lite layout, without CSP violation")
  void testSignInPage(final String browserName) {
    final Page page = harness.anonymous(browserName);
    final List<String> violations = cspViolations(page);

    page.navigate(harness.url(SIGN_IN));

    PlaywrightAssertions.assertThat(page.locator(".lite-panel.glass")).isVisible();
    PlaywrightAssertions.assertThat(page.locator("input[type=password]")).isVisible();
    assertEquals(List.of(), violations, "no violation of the Content Security Policy");
  }

  /**
   * Signed in as the administrator, the settings page is laid out by the signed-in layout; once its section is
   * opened, the card of the name is submitted in place: the page stays, the card is replaced by the answer of the
   * action, and its submit button turns green. No violation of the Content Security Policy is reported.
   *
   * @param browserName the browser.
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("browsers")
  @DisplayName("the card of the name is submitted in place")
  void testAsyncCardSubmit(final String browserName) {
    final Page page = harness.signedInAs(browserName, administratorId);
    final List<String> violations = cspViolations(page);

    page.navigate(harness.url(SETTINGS));
    PlaywrightAssertions.assertThat(page.locator("#app-sidebar")).isAttached();
    page.locator("[data-bs-target='#credentialsCollapse']").click();
    final Locator submit = page.locator("#name-card-submit");
    PlaywrightAssertions.assertThat(submit).isVisible();

    page.waitForResponse(response -> response.url().endsWith("/account/settings/name"), submit::click);

    PlaywrightAssertions.assertThat(page.locator("#name-card-submit"))
                        .hasClass(Pattern.compile("\\bbtn-success\\b"));
    PlaywrightAssertions.assertThat(page).hasURL(harness.url(SETTINGS));
    assertEquals(List.of(), violations, "no violation of the Content Security Policy");
  }


  /**
   * Signed in as the administrator, the sign-out button of the sidebar (a form posting its CSRF token) ends the
   * session: the browser lands on the sign-in page, and the settings page asks to sign in again.
   *
   * @param browserName the browser.
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("browsers")
  @DisplayName("the sign-out button of the sidebar ends the session")
  void testSignOut(final String browserName) {
    final Page page = harness.signedInAs(browserName, administratorId);
    page.setViewportSize(WIDE_VIEWPORT_WIDTH, WIDE_VIEWPORT_HEIGHT);
    final List<String> violations = cspViolations(page);

    page.navigate(harness.url(SETTINGS));
    page.locator("#app-sidebar form[action='/auth/signout'] button[type=submit]").click();

    PlaywrightAssertions.assertThat(page.locator("input[type=password]")).isVisible();
    page.navigate(harness.url(SETTINGS));
    PlaywrightAssertions.assertThat(page).hasURL(Pattern.compile(".*/auth/signin.*"));
    assertEquals(List.of(), violations, "no violation of the Content Security Policy");
  }

}
