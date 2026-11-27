package controllers;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.test.Helpers;
import repositories.AccountsRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Functional tests of {@link BrickLinkController}, not implemented yet: the synchronizations answer an empty
 * {@code 200 OK} to a signed-in account and require a session; the callback answers without session. They run
 * against the shared Play application, signing in as the administrator of the fixtures (read lock on
 * {@link TestResources#ACCOUNTS}).
 */
@DisplayName("BrickLinkController")
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
class BrickLinkControllerTest extends J5WithApplication {

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /**
   * A synchronization answers a signed-in account.
   *
   * @param what the synchronization.
   */
  @ParameterizedTest
  @ValueSource(strings = {"catalog", "inventory", "orders"})
  @DisplayName("A synchronization answers a signed-in account")
  void testSyncSignedIn(final String what) {
    final String id = instanceOf(AccountsRepository.class).getAdministrators().getFirst().getId().toString();
    final Http.RequestBuilder request = new Http.RequestBuilder().method(Helpers.GET).uri("/bricklink/sync/" + what)
                                                                 .session(SESSION_ACCOUNT_KEY, id);
    assertEquals(Http.Status.OK, resultFrom(request).status());
  }

  /**
   * A synchronization requires a session.
   *
   * @param what the synchronization.
   */
  @ParameterizedTest
  @ValueSource(strings = {"catalog", "inventory", "orders"})
  @DisplayName("A synchronization requires a session")
  void testSyncAnonymous(final String what) {
    final Http.RequestBuilder request = new Http.RequestBuilder().method(Helpers.GET).uri("/bricklink/sync/" + what);
    assertEquals(Http.Status.SEE_OTHER, resultFrom(request).status());
  }

  /** The callback answers without session. */
  @Test
  @DisplayName("The callback answers without session")
  void testCallback() {
    final Http.RequestBuilder request = CSRFTokenHelper.addCSRFToken(
        new Http.RequestBuilder().method(Helpers.POST).uri("/bricklink/callback"));
    assertEquals(Http.Status.OK, resultFrom(request).status());
  }

}
