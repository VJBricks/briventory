package controllers.settings;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import play.mvc.Http;
import play.test.Helpers;
import repositories.AccountsRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Functional tests of {@link SettingsController}: its pages are not implemented yet and answer
 * {@code 501 Not Implemented} to a signed-in account, and, as every page of the settings, they require a session.
 * <p>They run against the shared Play application and the database of the test configuration, signing in as the
 * administrator of the fixtures (read lock on {@link TestResources#ACCOUNTS}).</p>
 */
@DisplayName("SettingsController")
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
class SettingsControllerTest extends J5WithApplication {

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /**
   * A signed-in account reaches the page, not implemented yet.
   *
   * @param page the page of the settings.
   */
  @ParameterizedTest
  @ValueSource(strings = {"bricklink", "colors", "categories", "parts", "sets", "minifigures", "gears", "elements"})
  @DisplayName("A settings page answers 501 to a signed-in account")
  void testSignedIn(final String page) {
    final Account administrator = instanceOf(AccountsRepository.class).getAdministrators().getFirst();
    final Http.RequestBuilder request = new Http.RequestBuilder().method(Helpers.GET).uri("/settings/" + page)
                                                                 .session(SESSION_ACCOUNT_KEY,
                                                                          administrator.getId().toString());
    assertEquals(Http.Status.NOT_IMPLEMENTED, resultFrom(request).status());
  }

  /**
   * An anonymous request is redirected to the sign-in page.
   *
   * @param page the page of the settings.
   */
  @ParameterizedTest
  @ValueSource(strings = {"bricklink", "colors", "categories", "parts", "sets", "minifigures", "gears", "elements"})
  @DisplayName("A settings page requires a session")
  void testAnonymous(final String page) {
    final Http.RequestBuilder request = new Http.RequestBuilder().method(Helpers.GET).uri("/settings/" + page);
    assertEquals(Http.Status.SEE_OTHER, resultFrom(request).status());
  }

}
