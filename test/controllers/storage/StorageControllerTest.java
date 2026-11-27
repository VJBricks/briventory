package controllers.storage;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.AccountsRepository;

import java.util.Map;

/**
 * Functional tests of the storage page of {@link StorageController}, routed through the shared Play application (see
 * {@link J5WithApplication}) with the session of the administrator of the fixtures. They need the PostgreSQL database
 * of the test configuration, loaded with the fixtures (an active administrator), and read nothing they did not find.
 * <p>They hold {@link TestResources#ACCOUNTS} in read mode: the administrator they sign in as is never being deleted.
 */
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
@DisplayName("StorageController")
class StorageControllerTest extends J5WithApplication {

  /** The URI of the storage page. */
  private static final String STORAGE_URI = "/storage";

  /** The URI of the containers fragment, called by the script of the storage page. */
  private static final String CONTAINERS_URI = "/storage/containers";

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /**
   * Builds a request signed in as the first administrator of the fixtures.
   *
   * @param method the HTTP method.
   * @param uri the URI.
   *
   * @return the request builder.
   */
  private Http.RequestBuilder signedInRequest(final String method, final String uri) {
    final Account administrator = instanceOf(AccountsRepository.class).getAdministrators().getFirst();
    return new Http.RequestBuilder()
        .method(method)
        .uri(uri)
        .session(SESSION_ACCOUNT_KEY, administrator.getId().toString());
  }

  /**
   * A signed-in {@code GET /storage} answers {@code 200 OK} with the signed-in layout, the filter form pointing at the
   * containers action with its CSRF token, and the script of the page; no inline script remains.
   */
  @Test
  @DisplayName("GET /storage renders the filters and the storage script")
  void testStoragePage() {
    final Result result = resultFrom(signedInRequest(Helpers.GET, STORAGE_URI));
    final String content = Helpers.contentAsString(result);

    Assertions.assertEquals(Http.Status.OK, result.status());
    Assertions.assertTrue(content.contains("id=\"app-sidebar\""), "the page is laid out by the signedin template");
    Assertions.assertTrue(content.contains("data-containers-url=\"/storage/containers\""),
                          "the filter form names the containers action");
    Assertions.assertTrue(content.contains("name=\"csrfToken\""), "the filter form carries its CSRF token");
    Assertions.assertTrue(content.contains("/assets/js/storage.js"), "the script of the page is loaded");
    Assertions.assertFalse(content.contains("<script>"), "no inline script remains");
  }

  /**
   * A signed-in {@code POST /storage/containers} with valid filters answers {@code 200 OK} with the HTML fragment of
   * the containers.
   */
  @Test
  @DisplayName("POST /storage/containers with valid filters renders the containers")
  void testContainers() {
    final Result result = resultFrom(CSRFTokenHelper.addCSRFToken(
        signedInRequest(Helpers.POST, CONTAINERS_URI).bodyForm(Map.of("sharedContainers", "true",
                                                                      "privateContainers", "true"))));

    Assertions.assertEquals(Http.Status.OK, result.status());
  }

  /**
   * A signed-in {@code POST /storage/containers} whose filters cannot be bound (an identifier that is not a number)
   * answers {@code 400 Bad Request}, never an internal error.
   */
  @Test
  @DisplayName("POST /storage/containers with malformed filters is a bad request")
  void testContainersWithMalformedFilters() {
    final Result result = resultFrom(CSRFTokenHelper.addCSRFToken(
        signedInRequest(Helpers.POST, CONTAINERS_URI).bodyForm(Map.of("idContainerType", "not-a-number"))));

    Assertions.assertEquals(Http.Status.BAD_REQUEST, result.status());
  }

  /** An anonymous {@code GET /storage} is redirected to the sign-in page. */
  @Test
  @DisplayName("GET /storage without session is redirected")
  void testStoragePageAnonymous() {
    final Result result = resultFrom(new Http.RequestBuilder().method(Helpers.GET).uri(STORAGE_URI));

    Assertions.assertEquals(Http.Status.SEE_OTHER, result.status());
  }

  /**
   * The storage actions answer the forbidden page when the account of the session cannot be found: the authenticator
   * lets no such session through, but the controller guards its own entry points too. The actions are called directly.
   */
  @Test
  @DisplayName("The storage actions refuse a session without account")
  void testActionsWithoutAccount() {
    final StorageController controller = instanceOf(StorageController.class);
    final Http.Request request = CSRFTokenHelper.addCSRFToken(
        new Http.RequestBuilder().session(SESSION_ACCOUNT_KEY, String.valueOf(Long.MAX_VALUE))).build();
    Assertions.assertEquals(Http.Status.FORBIDDEN, controller.storage(request).status());
    Assertions.assertEquals(Http.Status.FORBIDDEN, controller.containers(request).status());
  }

  /** The pages of the lockers and of the locker sizes are not implemented yet. */
  @Test
  @DisplayName("The lockers pages are not implemented yet")
  void testNotImplemented() {
    Assertions.assertEquals(Http.Status.NOT_IMPLEMENTED,
                            resultFrom(signedInRequest(Helpers.GET, "/storage/lockers")).status());
    Assertions.assertEquals(Http.Status.NOT_IMPLEMENTED,
                            resultFrom(signedInRequest(Helpers.GET, "/storage/lockerSizes")).status());
  }

}
