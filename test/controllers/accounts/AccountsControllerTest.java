package controllers.accounts;

import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.api.test.CSRFTokenHelper;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.AccountsRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functional tests of {@link AccountsController}, routed through the shared Play application
 * ({@link J5WithApplication}) with the session of an account created for each test (its password known) and deleted
 * after it: the activity and settings pages, and each card of the settings (name, e-mail address, credentials, tokens
 * of BrickLink, BrickSet and Rebrickable), with valid and invalid submissions and the deletion of the tokens.
 * <p>The tests create accounts: they hold {@link TestResources#ACCOUNTS} in read-write mode. They need the PostgreSQL
 * database of the test configuration.</p>
 */
@DisplayName("AccountsController")
@ResourceLock(TestResources.ACCOUNTS)
class AccountsControllerTest extends J5WithApplication {

  /** The key of the session holding the id of the signed-in account (see {@code SessionHelper}). */
  private static final String SESSION_ACCOUNT_KEY = "iduser";
  /** The password of the account of the tests. */
  private static final String PASSWORD = "Tr0ub4dor&3-Briventory-Accounts";
  /** The settings page. */
  private static final String SETTINGS = "/account/settings";

  /** The repository of the accounts. */
  private AccountsRepository accountsRepository;
  /** The account of the current test. */
  private Account account;

  /** Creates the account of the test, with an e-mail address of its own. */
  @BeforeEach
  void createAccount() {
    accountsRepository = instanceOf(AccountsRepository.class);
    account = new Account().setFirstname("Accounts").setLastname("Controller")
                           .setEmail("accounts." + UUID.randomUUID() + "@example.org")
                           .setClearPassword(PASSWORD).setAdministrator(false).setLocked(false);
    accountsRepository.persist(account);
  }

  /** Deletes the account of the test. */
  @AfterEach
  void deleteAccount() {
    accountsRepository.findById(account.getId()).ifPresent(accountsRepository::delete);
  }

  /**
   * Builds a request signed in as the account of the test.
   *
   * @param method the HTTP method.
   * @param uri    the URI.
   *
   * @return the request builder.
   */
  private Http.RequestBuilder signedIn(final String method, final String uri) {
    return new Http.RequestBuilder().method(method).uri(uri)
                                    .session(SESSION_ACCOUNT_KEY, account.getId().toString());
  }

  /**
   * Submits a card of the settings, with its CSRF token.
   *
   * @param uri    the action of the card.
   * @param fields the fields of the form.
   *
   * @return the result.
   */
  private Result submit(final String uri, final Map<String, String> fields) {
    return resultFrom(CSRFTokenHelper.addCSRFToken(signedIn(Helpers.POST, uri).bodyForm(fields)));
  }

  /**
   * Deletes the tokens of a service, with the CSRF token as a header (as the TypeScript module sends it).
   *
   * @param uri the action deleting the tokens.
   *
   * @return the result.
   */
  private Result delete(final String uri) {
    return resultFrom(CSRFTokenHelper.addCSRFToken(signedIn(Helpers.DELETE, uri)));
  }

  /** @return the account of the test, as it is in the database. */
  private Account reload() {
    return accountsRepository.findById(account.getId()).orElseThrow();
  }

  /** The activity page renders for the signed-in account. */
  @Test
  @DisplayName("GET /account/activities renders")
  void testActivity() {
    final Result result = resultFrom(signedIn(Helpers.GET, "/account/activities"));
    assertEquals(Http.Status.OK, result.status());
  }

  /** The settings page renders every card of the account, without tokens yet. */
  @Test
  @DisplayName("GET /account/settings renders every card")
  void testSettings() {
    final Result result = resultFrom(signedIn(Helpers.GET, SETTINGS));
    final String content = Helpers.contentAsString(result);

    assertEquals(Http.Status.OK, result.status());
    for (final String card : new String[]{"email-card", "name-card", "credentials-card", "bricklink-tokens-card",
                                          "brickset-tokens-card", "rebrickable-tokens-card"}) {
      assertTrue(content.contains("id=\"" + card + "\""), card + " is rendered");
    }
  }

  /** A valid name is saved; a blank one is refused with {@code 400}. */
  @Test
  @DisplayName("The name card saves a valid name and refuses a blank one")
  void testUpdateName() {
    assertEquals(Http.Status.OK, submit("/account/settings/name",
                                        Map.of("firstname", "Grace", "lastname", "Hopper")).status());
    assertEquals("Grace", reload().getFirstname());
    assertEquals("Hopper", reload().getLastname());

    assertEquals(Http.Status.BAD_REQUEST, submit("/account/settings/name",
                                                 Map.of("firstname", "", "lastname", "Hopper")).status());
  }

  /** A new valid e-mail address is saved; a malformed one is refused with {@code 400}. */
  @Test
  @DisplayName("The e-mail card saves a valid address and refuses a malformed one")
  void testUpdateEmail() {
    final String newEmail = "accounts.new." + UUID.randomUUID() + "@example.org";
    assertEquals(Http.Status.OK, submit("/account/settings/email",
                                        Map.of("idAccount", account.getId().toString(), "email", newEmail))
        .status());
    assertEquals(newEmail, reload().getEmail());

    assertEquals(Http.Status.BAD_REQUEST, submit("/account/settings/email",
                                                 Map.of("idAccount", account.getId().toString(), "email", ""))
        .status());
  }

  /** A change of password with a wrong current password is refused with {@code 400}, the password unchanged. */
  @Test
  @DisplayName("The credentials card refuses a wrong current password")
  void testUpdateCredentialsWrongCurrent() {
    final String strong = "Correct-Horse-Battery-Staple-Accounts!";
    final Result result = submit("/account/settings/credentials",
                                 Map.of("idAccount", account.getId().toString(), "currentPassword", "wrong",
                                        "newPassword", strong, "newPasswordRepeated", strong));
    assertEquals(Http.Status.BAD_REQUEST, result.status());
    assertEquals(account.getPassword(), reload().getPassword());
  }

  /** A change of password whose fields are missing is refused with {@code 400}, never an internal error. */
  @Test
  @DisplayName("The credentials card refuses missing fields")
  void testUpdateCredentialsMissingFields() {
    final Result result = submit("/account/settings/credentials", Map.of("idAccount", account.getId().toString()));
    assertEquals(Http.Status.BAD_REQUEST, result.status());
  }

  /**
   * A valid e-mail card naming another account than the one of the session (a forged form) is refused with
   * {@code 400}, and the address of neither account changes.
   */
  @Test
  @DisplayName("The e-mail card refuses a form naming another account")
  void testUpdateEmailOfAnotherAccount() {
    final Account other = createOtherAccount();
    try {
      final Result result = submit("/account/settings/email",
                                   Map.of("idAccount", other.getId().toString(),
                                          "email", "accounts.forged." + UUID.randomUUID() + "@example.org"));
      assertEquals(Http.Status.BAD_REQUEST, result.status());
      assertEquals(other.getEmail(), accountsRepository.findById(other.getId()).orElseThrow().getEmail());
      assertEquals(account.getEmail(), reload().getEmail());
    } finally {
      accountsRepository.delete(other);
    }
  }

  /**
   * A valid credentials card naming another account than the one of the session (a forged form, with the password of
   * that account) is refused with {@code 400}, and the password of neither account changes.
   */
  @Test
  @DisplayName("The credentials card refuses a form naming another account")
  void testUpdateCredentialsOfAnotherAccount() {
    final Account other = createOtherAccount();
    final String strong = "Correct-Horse-Battery-Staple-Accounts!";
    try {
      final Result result = submit("/account/settings/credentials",
                                   Map.of("idAccount", other.getId().toString(), "currentPassword", PASSWORD,
                                          "newPassword", strong, "newPasswordRepeated", strong));
      assertEquals(Http.Status.BAD_REQUEST, result.status());
      assertEquals(other.getPassword(), accountsRepository.findById(other.getId()).orElseThrow().getPassword());
      assertEquals(account.getPassword(), reload().getPassword());
    } finally {
      accountsRepository.delete(other);
    }
  }

  /** @return a second account, with the password of the tests, persisted; the caller deletes it. */
  private Account createOtherAccount() {
    final Account other = new Account().setFirstname("Other").setLastname("Account")
                                       .setEmail("accounts.other." + UUID.randomUUID() + "@example.org")
                                       .setClearPassword(PASSWORD).setAdministrator(false).setLocked(false);
    accountsRepository.persist(other);
    return other;
  }

  /**
   * The actions of the account answer the forbidden page when the account of the session cannot be found: the
   * authenticator lets no such session through, but the controller guards its own entry points too. The actions are
   * called directly, with the session of an account that does not exist.
   */
  @Test
  @DisplayName("The actions refuse a session without account")
  void testActionsWithoutAccount() {
    final AccountsController controller = instanceOf(AccountsController.class);
    final Http.Request request = CSRFTokenHelper.addCSRFToken(
        new Http.RequestBuilder().session(SESSION_ACCOUNT_KEY, String.valueOf(Long.MAX_VALUE))).build();
    for (final Result result : new Result[]{controller.activity(request), controller.settings(request),
                                            controller.updateEmail(request), controller.updateName(request),
                                            controller.updateCredentials(request),
                                            controller.updateBrickLinkTokens(request),
                                            controller.deleteBrickLinkTokens(request),
                                            controller.updateBrickSetTokens(request),
                                            controller.deleteBrickSetTokens(request),
                                            controller.updateRebrickableTokens(request),
                                            controller.deleteRebrickableTokens(request)}) {
      assertEquals(Http.Status.FORBIDDEN, result.status());
    }
  }

  /** The BrickLink tokens are saved, shown with their deletion, refused when incomplete, and deleted. */
  @Test
  @DisplayName("The BrickLink tokens are saved, refused when incomplete, and deleted")
  void testBrickLinkTokens() {
    final Map<String, String> tokens = new HashMap<>(Map.of("idAccount", account.getId().toString(),
                                                            "consumerKey", "ck", "consumerSecret", "cs",
                                                            "tokenValue", "tv", "tokenSecret", "ts"));
    final Result saved = submit("/account/settings/bricklink", tokens);
    assertEquals(Http.Status.OK, saved.status());
    assertTrue(Helpers.contentAsString(saved).contains("bricklink-tokens-card-delete"), "the deletion is offered");
    assertTrue(reload().getBrickLinkTokens().isPresent());

    tokens.put("tokenSecret", "");
    assertEquals(Http.Status.BAD_REQUEST, submit("/account/settings/bricklink", tokens).status());

    assertEquals(Http.Status.OK, delete("/account/settings/bricklink").status());
    assertFalse(reload().getBrickLinkTokens().isPresent());
  }

  /** The BrickSet tokens are saved, refused when incomplete, and deleted. */
  @Test
  @DisplayName("The BrickSet tokens are saved, refused when incomplete, and deleted")
  void testBrickSetTokens() {
    final Map<String, String> tokens = new HashMap<>(Map.of("idAccount", account.getId().toString(),
                                                            "apiKey", "key", "username", "user",
                                                            "password", "secret"));
    assertEquals(Http.Status.OK, submit("/account/settings/brickset", tokens).status());
    assertTrue(reload().getBrickSetTokens().isPresent());

    tokens.put("apiKey", "");
    assertEquals(Http.Status.BAD_REQUEST, submit("/account/settings/brickset", tokens).status());

    assertEquals(Http.Status.OK, delete("/account/settings/brickset").status());
    assertFalse(reload().getBrickSetTokens().isPresent());
  }

  /** The Rebrickable key is saved, refused when blank, and deleted; the settings page then offers its deletion. */
  @Test
  @DisplayName("The Rebrickable key is saved, refused when blank, and deleted")
  void testRebrickableTokens() {
    assertEquals(Http.Status.OK, submit("/account/settings/rebrickable",
                                        Map.of("idAccount", account.getId().toString(), "key", "rebrickable"))
        .status());
    assertTrue(reload().getRebrickableTokens().isPresent());
    assertTrue(Helpers.contentAsString(resultFrom(signedIn(Helpers.GET, SETTINGS)))
                      .contains("rebrickable-tokens-card-delete"), "the settings offer the deletion");

    assertEquals(Http.Status.BAD_REQUEST, submit("/account/settings/rebrickable",
                                                 Map.of("idAccount", account.getId().toString(), "key", ""))
        .status());

    assertEquals(Http.Status.OK, delete("/account/settings/rebrickable").status());
    assertFalse(reload().getRebrickableTokens().isPresent());
  }

}
