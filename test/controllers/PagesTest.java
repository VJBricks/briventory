package controllers;

import controllers.auth.AdminSignUpForm;
import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.api.test.CSRFTokenHelper;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.AccountsRepository;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the pages that the other suites do not reach: the maintenance and status pages
 * ({@link MaintenanceController}), the index and minifigures pages of a signed-in account, the error pages, and the
 * administrator sign-up page, closed once an administrator exists and therefore rendered directly with its templates.
 * <p>The tests run against the shared Play application and the PostgreSQL database of the test configuration, loaded
 * with the fixtures (an active administrator, so the application is not in maintenance); they sign in as that
 * administrator, hence the read lock on {@link TestResources#ACCOUNTS}.</p>
 */
@DisplayName("Pages")
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
class PagesTest extends J5WithApplication {

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /**
   * Builds a request signed in as the first administrator of the fixtures.
   *
   * @param uri the URI.
   *
   * @return the request builder.
   */
  private Http.RequestBuilder signedIn(final String uri) {
    final Account administrator = instanceOf(AccountsRepository.class).getAdministrators().getFirst();
    return new Http.RequestBuilder().method(Helpers.GET).uri(uri)
                                    .session(SESSION_ACCOUNT_KEY, administrator.getId().toString());
  }

  /** @return a request carrying a CSRF token, for the templates rendered directly (their forms need one). */
  private static Http.Request request() {
    return CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest()).build();
  }

  /** @return the messages of the request of {@link #request()}. */
  private Messages messages() {
    return instanceOf(MessagesApi.class).preferred(request());
  }

  /** The maintenance page answers {@code 503 Service Unavailable}. */
  @Test
  @DisplayName("GET /maintenance answers 503")
  void testMaintenance() {
    final Result result = resultFrom(new Http.RequestBuilder().method(Helpers.GET).uri("/maintenance"));
    assertEquals(Http.Status.SERVICE_UNAVAILABLE, result.status());
    assertTrue(Helpers.contentAsString(result).contains(messages().at("maintenance.string")));
  }

  /** Outside maintenance, the status page answers {@code 400 Bad Request}: it is only meant for the maintenance. */
  @Test
  @DisplayName("GET /status outside maintenance answers 400")
  void testStatusOutsideMaintenance() {
    final Result result = resultFrom(new Http.RequestBuilder().method(Helpers.GET).uri("/status"));
    assertEquals(Http.Status.BAD_REQUEST, result.status());
  }

  /** The status page shows its tips for each missing condition, and none when everything is ready. */
  @Test
  @DisplayName("The status page shows the tips of the missing conditions")
  void testStatusView() {
    final views.html.status status = instanceOf(views.html.status.class);
    final String missing = status.render(false, false, request(), messages()).body();
    final String ready = status.render(true, true, request(), messages()).body();

    assertTrue(missing.contains(messages().at("status.databaseVersion.tips")), "the database tip is shown");
    assertTrue(missing.contains("/auth/admin/signup"), "the administrator tip links to the sign-up");
    assertFalse(ready.contains("class=\"text-danger tips\""), "no tip when everything is ready");
  }

  /** The error pages render their message. */
  @Test
  @DisplayName("The error pages render")
  void testErrorViews() {
    final String notFound = instanceOf(views.html.errors.notFound.class).render(request(), messages()).body();
    final String badRequest = instanceOf(views.html.errors.badRequest.class).render(request(), messages()).body();
    assertTrue(notFound.contains(messages().at("notfound.string")));
    assertFalse(badRequest.isBlank());
  }

  /** An unknown path answers {@code 404 Not Found}. */
  @Test
  @DisplayName("An unknown path answers 404")
  void testUnknownPath() {
    final Result result = resultFrom(signedIn("/no/such/page"));
    assertEquals(Http.Status.NOT_FOUND, result.status());
  }

  /** The index page renders for a signed-in account. */
  @Test
  @DisplayName("GET / renders the index of a signed-in account")
  void testIndex() {
    final Result result = resultFrom(signedIn("/"));
    assertEquals(Http.Status.OK, result.status());
    assertTrue(Helpers.contentAsString(result).contains("id=\"app-sidebar\""));
  }

  /** The minifigures page renders for a signed-in account. */
  @Test
  @DisplayName("GET /mf renders for a signed-in account")
  void testMiniFigures() {
    assertEquals(Http.Status.OK, resultFrom(signedIn("/mf")).status());
  }

  /** The administrator sign-up page renders its form, and the errors of a form that failed its validation. */
  @Test
  @DisplayName("The administrator sign-up page renders its form and its errors")
  void testAdminSignUpView() {
    final views.html.auth.adminSignUp adminSignUp = instanceOf(views.html.auth.adminSignUp.class);
    final Form<AdminSignUpForm> empty = instanceOf(FormFactory.class).form(AdminSignUpForm.class);
    final String page = adminSignUp.render(empty, request(), messages()).body();
    assertTrue(page.contains("name=\"passwordRepetition\""), "the form is rendered");

    final Form<AdminSignUpForm> invalid = empty.bind(messages().lang(), play.libs.typedmap.TypedMap.empty(),
                                                     Map.of("firstname", ""));
    final String withErrors = adminSignUp.render(invalid, request(), messages()).body();
    assertTrue(withErrors.contains(messages().at("error.required")), "the errors are rendered");
  }

}
