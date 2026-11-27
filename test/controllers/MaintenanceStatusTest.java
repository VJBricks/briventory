package controllers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.i18n.MessagesApi;
import play.mvc.Http;
import play.test.Helpers;
import repositories.AccountsRepository;
import repositories.ConfigurationRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests of the status page of {@link MaintenanceController} in every state of the application: it is shown while
 * the database is not initialized or has no active administrator, and refused ({@code 400}) otherwise. The
 * repositories are Mockito mocks, so that the states the shared database cannot take are reached; the templates and
 * the messages come from the shared Play application ({@link J5WithApplication}).
 */
@DisplayName("MaintenanceController status")
class MaintenanceStatusTest extends J5WithApplication {

  /** The mocked repository of the accounts. */
  private AccountsRepository accountsRepository;
  /** The mocked repository of the configuration. */
  private ConfigurationRepository configurationRepository;
  /** The controller under test. */
  private MaintenanceController controller;

  /** Creates the controller, with the mocked repositories and the templates of the application. */
  @BeforeEach
  void prepare() {
    accountsRepository = mock(AccountsRepository.class);
    configurationRepository = mock(ConfigurationRepository.class);
    controller = new MaintenanceController(instanceOf(MessagesApi.class), accountsRepository, configurationRepository,
                                           instanceOf(views.html.errors.maintenance.class),
                                           instanceOf(views.html.errors.badRequest.class),
                                           instanceOf(views.html.status.class));
  }

  /**
   * Gives the state of the application and returns the status of the status page.
   *
   * @param databaseInitialized whether the database is initialized.
   * @param activeAdministrator whether an active administrator exists.
   *
   * @return the HTTP status of the page.
   */
  private int status(final boolean databaseInitialized, final boolean activeAdministrator) {
    when(configurationRepository.isDatabaseInitialized()).thenReturn(databaseInitialized);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(activeAdministrator);
    return controller.status(Helpers.fakeRequest().build()).status();
  }

  /** A database that is not initialized shows the status page. */
  @Test
  void databaseNotInitialized() {
    assertEquals(Http.Status.OK, status(false, true));
  }

  /** A database without active administrator shows the status page. */
  @Test
  void noActiveAdministrator() {
    assertEquals(Http.Status.OK, status(true, false));
  }

  /** Outside maintenance, the status page is refused. */
  @Test
  void outsideMaintenance() {
    assertEquals(Http.Status.BAD_REQUEST, status(true, true));
  }

}
