package views;

import controllers.accounts.BrickLinkTokensForm;
import controllers.accounts.BrickSetTokensForm;
import controllers.accounts.CredentialsForm;
import controllers.accounts.EmailForm;
import controllers.accounts.NameForm;
import controllers.accounts.RebrickableTokensForm;
import controllers.auth.AdminSignUpForm;
import controllers.auth.SignInForm;
import controllers.storage.FilterForm;
import jupiter.J5WithApplication;
import jupiter.TestResources;
import models.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import play.api.test.CSRFTokenHelper;
import play.core.j.PlayFormsMagicForJava;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.mvc.Call;
import play.mvc.Http;
import play.test.Helpers;
import play.twirl.api.Html;
import repositories.AccountsRepository;
import views.html.helper.FieldElements;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tests of the two members Twirl generates for every template besides {@code render}: {@code f}, the template as a
 * curried function, and {@code ref}, the template itself. Each template is rendered through {@code f} and through
 * {@code render} with the same arguments, and both renderings must be identical; {@code ref} must give the template.
 * <p>Twirl generates a template without dependency as a Scala object (called statically here) and a template with
 * dependencies as an injectable class (created by the injector of the shared Play application,
 * {@link J5WithApplication}). The templates of a signed-in account receive the administrator of the fixtures, read
 * only, hence the read lock on {@link TestResources#ACCOUNTS}.</p>
 */
@DisplayName("Twirl templates: f and ref")
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
class TemplatesFunctionTest extends J5WithApplication {

  /** The title given to the layouts. */
  private static final String TITLE = "Title";
  /** The content given to the layouts. */
  private static final Html CONTENT = new Html("<p>Content</p>");
  /** No stylesheet nor script for the layouts. */
  private static final List<Call> NO_CALLS = List.of();

  /** The request of the renderings, with a CSRF token (the forms need one). */
  private Http.Request request;
  /** The messages of {@link #request}. */
  private Messages messages;
  /** The form factory of the application. */
  private FormFactory forms;
  /** The administrator of the fixtures. */
  private Account account;

  /** Prepares the request, its messages, the form factory and the account of the renderings. */
  @BeforeEach
  void prepare() {
    request = CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest()).build();
    messages = instanceOf(MessagesApi.class).preferred(request);
    forms = instanceOf(FormFactory.class);
    account = instanceOf(AccountsRepository.class).getAdministrators().getFirst();
  }

  /**
   * Asserts that a template gives itself through {@code ref} and renders the same through {@code f} and
   * {@code render}.
   *
   * @param reference what {@code ref} returned.
   * @param byRender the rendering of {@code render}.
   * @param byFunction the rendering of {@code f}.
   */
  private static void assertSameRendering(final Object reference, final Html byRender, final Html byFunction) {
    assertNotNull(reference, "ref gives the template");
    assertEquals(byRender.body(), byFunction.body(), "f renders as render does");
  }

  /** The cards and the page of the account settings, and the activity page. */
  @Test
  @DisplayName("Account templates")
  void testAccountTemplates() {
    final Form<EmailForm> email = forms.form(EmailForm.class);
    final Form<NameForm> name = forms.form(NameForm.class);
    final Form<CredentialsForm> credentials = forms.form(CredentialsForm.class);
    final Form<BrickLinkTokensForm> brickLink = forms.form(BrickLinkTokensForm.class);
    final Form<BrickSetTokensForm> brickSet = forms.form(BrickSetTokensForm.class);
    final Form<RebrickableTokensForm> rebrickable = forms.form(RebrickableTokensForm.class);
    final views.html.accounts.activity activity = instanceOf(views.html.accounts.activity.class);
    final views.html.accounts.settings settings = instanceOf(views.html.accounts.settings.class);

    assertSameRendering(activity.ref(), activity.render(account, request, messages),
                        activity.f().apply(account).apply(request, messages));
    assertSameRendering(views.html.accounts.emailCard.ref(),
                        views.html.accounts.emailCard.render(email, request, messages),
                        views.html.accounts.emailCard.f().apply(email).apply(request, messages));
    assertSameRendering(views.html.accounts.nameCard.ref(),
                        views.html.accounts.nameCard.render(name, request, messages),
                        views.html.accounts.nameCard.f().apply(name).apply(request, messages));
    assertSameRendering(views.html.accounts.credentialsCard.ref(),
                        views.html.accounts.credentialsCard.render(credentials, request, messages),
                        views.html.accounts.credentialsCard.f().apply(credentials).apply(request, messages));
    assertSameRendering(views.html.accounts.brickLinkTokensCard.ref(),
                        views.html.accounts.brickLinkTokensCard.render(brickLink, request, messages),
                        views.html.accounts.brickLinkTokensCard.f().apply(brickLink).apply(request, messages));
    assertSameRendering(views.html.accounts.brickSetTokensCard.ref(),
                        views.html.accounts.brickSetTokensCard.render(brickSet, request, messages),
                        views.html.accounts.brickSetTokensCard.f().apply(brickSet).apply(request, messages));
    assertSameRendering(views.html.accounts.rebrickableTokensCard.ref(),
                        views.html.accounts.rebrickableTokensCard.render(rebrickable, request, messages),
                        views.html.accounts.rebrickableTokensCard.f().apply(rebrickable).apply(request, messages));
    assertSameRendering(settings.ref(),
                        settings.render(account, email, name, credentials, brickLink, brickSet, rebrickable, request,
                                        messages),
                        settings.f().apply(account, email, name, credentials, brickLink, brickSet, rebrickable)
                                .apply(request, messages));
  }

  /** The sign-in and administrator sign-up pages. */
  @Test
  @DisplayName("Authentication templates")
  void testAuthTemplates() {
    final Form<SignInForm> signInForm = forms.form(SignInForm.class);
    final Form<AdminSignUpForm> adminSignUpForm = forms.form(AdminSignUpForm.class);
    final views.html.auth.signIn signIn = instanceOf(views.html.auth.signIn.class);
    final views.html.auth.adminSignUp adminSignUp = instanceOf(views.html.auth.adminSignUp.class);

    assertSameRendering(signIn.ref(), signIn.render(signInForm, messages, request),
                        signIn.f().apply(signInForm).apply(messages, request));
    assertSameRendering(adminSignUp.ref(), adminSignUp.render(adminSignUpForm, request, messages),
                        adminSignUp.f().apply(adminSignUpForm).apply(request, messages));
  }

  /** The error pages, the credits and the status page. */
  @Test
  @DisplayName("Error, credits and status templates")
  void testPublicTemplates() {
    final views.html.errors.badRequest badRequest = instanceOf(views.html.errors.badRequest.class);
    final views.html.errors.forbidden forbidden = instanceOf(views.html.errors.forbidden.class);
    final views.html.errors.maintenance maintenance = instanceOf(views.html.errors.maintenance.class);
    final views.html.errors.notFound notFound = instanceOf(views.html.errors.notFound.class);
    final views.html.credits credits = instanceOf(views.html.credits.class);
    final views.html.status status = instanceOf(views.html.status.class);

    assertSameRendering(badRequest.ref(), badRequest.render(request, messages),
                        badRequest.f().apply().apply(request, messages));
    assertSameRendering(forbidden.ref(), forbidden.render(request, messages),
                        forbidden.f().apply().apply(request, messages));
    assertSameRendering(maintenance.ref(), maintenance.render(request, messages),
                        maintenance.f().apply().apply(request, messages));
    assertSameRendering(notFound.ref(), notFound.render(request, messages),
                        notFound.f().apply().apply(request, messages));
    assertSameRendering(credits.ref(), credits.render(request, messages),
                        credits.f().apply().apply(request, messages));
    assertSameRendering(status.ref(), status.render(true, false, request, messages),
                        status.f().apply(true, false).apply(request, messages));
  }

  /** The index and minifigures pages of a signed-in account. */
  @Test
  @DisplayName("Signed-in pages templates")
  void testSignedInPages() {
    final views.html.index index = instanceOf(views.html.index.class);
    final views.html.minifigures.index minifigures = instanceOf(views.html.minifigures.index.class);

    assertSameRendering(index.ref(), index.render(account, request, messages),
                        index.f().apply(account).apply(request, messages));
    assertSameRendering(minifigures.ref(), minifigures.render(account, request, messages),
                        minifigures.f().apply(account).apply(request, messages));
  }

  /** The storage page, its widgets and the list of containers. */
  @Test
  @DisplayName("Storage templates")
  void testStorageTemplates() {
    final Form<FilterForm> filter = forms.form(FilterForm.class);
    final views.html.storage.storage storage = instanceOf(views.html.storage.storage.class);

    assertSameRendering(storage.ref(),
                        storage.render(account, filter, List.of(), List.of(), List.of(), List.of(), request, messages),
                        storage.f().apply(account, filter, List.of(), List.of(), List.of(), List.of())
                               .apply(request, messages));
    assertSameRendering(views.html.storage.containers.ref(),
                        views.html.storage.containers.render(List.of(), messages),
                        views.html.storage.containers.f().apply(List.of()).apply(messages));
    assertSameRendering(views.html.storage.unusedContainerTypesWidget.ref(),
                        views.html.storage.unusedContainerTypesWidget.render(account, List.of(), messages),
                        views.html.storage.unusedContainerTypesWidget.f().apply(account, List.of()).apply(messages));
    assertSameRendering(views.html.storage.unusedLockerSizesWidget.ref(),
                        views.html.storage.unusedLockerSizesWidget.render(account, List.of(), messages),
                        views.html.storage.unusedLockerSizesWidget.f().apply(account, List.of()).apply(messages));
  }

  /** The layouts of the pages. */
  @Test
  @DisplayName("Layout templates")
  void testLayouts() {
    final views.html.templates.main main = instanceOf(views.html.templates.main.class);
    final views.html.templates.lite lite = instanceOf(views.html.templates.lite.class);
    final views.html.templates.error error = instanceOf(views.html.templates.error.class);
    final views.html.templates.signedin signedIn = instanceOf(views.html.templates.signedin.class);

    assertSameRendering(main.ref(), main.render(TITLE, NO_CALLS, NO_CALLS, CONTENT, request, messages),
                        main.f().apply(TITLE, NO_CALLS, NO_CALLS).apply(CONTENT).apply(request, messages));
    assertSameRendering(lite.ref(), lite.render(TITLE, NO_CALLS, NO_CALLS, CONTENT, request, messages),
                        lite.f().apply(TITLE, NO_CALLS, NO_CALLS).apply(CONTENT).apply(request, messages));
    assertSameRendering(error.ref(), error.render(TITLE, CONTENT, request, messages),
                        error.f().apply(TITLE).apply(CONTENT).apply(request, messages));
    assertSameRendering(signedIn.ref(),
                        signedIn.render(TITLE, account, NO_CALLS, NO_CALLS, CONTENT, request, messages),
                        signedIn.f().apply(TITLE, account, NO_CALLS, NO_CALLS).apply(CONTENT)
                                .apply(request, messages));
  }

  /** The Bootstrap field constructor, given the elements of a field of a form. */
  @Test
  @DisplayName("Field constructor template")
  void testFieldConstructor() {
    final Form<SignInForm> signIn = forms.form(SignInForm.class);
    final FieldElements elements = new FieldElements("email",
                                                     PlayFormsMagicForJava.javaFieldtoScalaField(signIn.field("email")),
                                                     new Html("<input id=\"email\">"),
                                                     scala.collection.immutable.Map$.MODULE$.empty(),
                                                     messages.asScala());

    assertSameRendering(views.html.templates.bootstrapFieldConstructor.ref(),
                        views.html.templates.bootstrapFieldConstructor.render(elements),
                        views.html.templates.bootstrapFieldConstructor.f().apply(elements));
  }

}
