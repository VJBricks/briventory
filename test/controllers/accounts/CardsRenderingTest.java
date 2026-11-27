package controllers.accounts;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.api.test.CSRFTokenHelper;
import play.data.FormFactory;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.mvc.Http;
import play.test.Helpers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rendering tests of the cards of the settings: an error of the whole form (not of one field) is shown at the top of
 * each card. The templates are rendered directly, with the messages and the form factory of the shared Play application
 * ({@link J5WithApplication}); nothing is read from the database.
 */
@DisplayName("Settings cards rendering")
class CardsRenderingTest extends J5WithApplication {

  /** The key of the global error of the tests, existing in the message files. */
  private static final String GLOBAL_ERROR = "account.settings.error.user.invalid";

  /** Every card shows the global error of its form. */
  @Test
  @DisplayName("Every card shows the global error of its form")
  void testGlobalErrors() {
    final Http.Request request = CSRFTokenHelper.addCSRFToken(Helpers.fakeRequest()).build();
    final Messages messages = instanceOf(MessagesApi.class).preferred(request);
    final FormFactory forms = instanceOf(FormFactory.class);
    final String expected = messages.at(GLOBAL_ERROR);

    final List<String> cards = List.of(
        views.html.accounts.emailCard.render(forms.form(EmailForm.class).withGlobalError(GLOBAL_ERROR), request,
                                             messages).body(),
        views.html.accounts.nameCard.render(forms.form(NameForm.class).withGlobalError(GLOBAL_ERROR), request,
                                            messages).body(),
        views.html.accounts.credentialsCard.render(forms.form(CredentialsForm.class).withGlobalError(GLOBAL_ERROR),
                                                   request, messages).body(),
        views.html.accounts.brickLinkTokensCard.render(
            forms.form(BrickLinkTokensForm.class).withGlobalError(GLOBAL_ERROR), request, messages).body(),
        views.html.accounts.brickSetTokensCard.render(
            forms.form(BrickSetTokensForm.class).withGlobalError(GLOBAL_ERROR), request, messages).body(),
        views.html.accounts.rebrickableTokensCard.render(
            forms.form(RebrickableTokensForm.class).withGlobalError(GLOBAL_ERROR), request, messages).body());

    for (final String card : cards) {
      assertTrue(card.contains(expected), "the global error is shown");
    }
  }

}
