package globalhandlers;

import controllers.MaintenanceController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import play.api.http.JavaCompatibleHttpRequestHandler;
import play.api.mvc.Handler;
import play.http.HandlerForRequest;
import play.mvc.EssentialAction;
import play.mvc.Http;
import play.mvc.Results;
import play.test.Helpers;
import repositories.AccountsRepository;
import repositories.ConfigurationRepository;
import scala.Tuple2;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link CustomHttpRequestHandler}: outside maintenance, a request goes to the handler of Play; while
 * the database is not initialized, has no active administrator or cannot be read, every request is answered by the
 * maintenance page, except the paths that stay open ({@code /maintenance}, {@code /status}, {@code /auth},
 * {@code /assets}, {@code /robots.txt}). The repositories, the maintenance controller and the handler of Play are
 * Mockito mocks: neither the application nor the database is needed.
 */
@DisplayName("CustomHttpRequestHandler")
@ExtendWith(MockitoExtension.class)
class CustomHttpRequestHandlerTest {

  /** A path closed during the maintenance. */
  private static final String CLOSED_PATH = "/storage";

  /** The mocked handler of Play. */
  @Mock
  private JavaCompatibleHttpRequestHandler underlying;
  /** The mocked controller of the maintenance page. */
  @Mock
  private MaintenanceController maintenanceController;
  /** The mocked repository of the configuration. */
  @Mock
  private ConfigurationRepository configurationRepository;
  /** The mocked repository of the accounts. */
  @Mock
  private AccountsRepository accountsRepository;
  /** The mocked handler Play gives outside maintenance. */
  @Mock
  private Handler playHandler;

  /** The handler under test. */
  private CustomHttpRequestHandler handler;

  /** Creates the handler under test. */
  @BeforeEach
  void prepare() {
    handler = new CustomHttpRequestHandler(underlying, maintenanceController, configurationRepository,
                                           accountsRepository);
  }

  /**
   * Builds a request.
   *
   * @param path the path.
   *
   * @return the request.
   */
  private static Http.Request request(final String path) {
    return Helpers.fakeRequest(Helpers.GET, path).build();
  }

  /**
   * Makes the handler of Play answer the given request.
   *
   * @param request the request.
   */
  private void playAnswers(final Http.Request request) {
    when(underlying.handlerForRequest(any())).thenReturn(Tuple2.apply(request.asScala(), playHandler));
  }

  /**
   * Asserts that the request is answered by the maintenance page, and not by Play.
   *
   * @param request the request.
   */
  private void assertMaintenance(final Http.Request request) {
    when(maintenanceController.maintenance(any())).thenReturn(Results.status(Http.Status.SERVICE_UNAVAILABLE));

    final HandlerForRequest result = handler.handlerForRequest(request);
    assertInstanceOf(EssentialAction.class, result.getHandler()).apply(request);

    verify(maintenanceController).maintenance(any());
    verify(underlying, never()).handlerForRequest(any());
  }

  /** An initialized database with an active administrator: the request goes to Play. */
  @Test
  void outsideMaintenance() {
    final Http.Request request = request(CLOSED_PATH);
    when(configurationRepository.isDatabaseInitialized()).thenReturn(true);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(true);
    playAnswers(request);

    assertSame(playHandler, handler.handlerForRequest(request).getHandler());
  }

  /** A database that is not initialized puts the application in maintenance. */
  @Test
  void databaseNotInitialized() {
    when(configurationRepository.isDatabaseInitialized()).thenReturn(false);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(true);

    assertMaintenance(request(CLOSED_PATH));
  }

  /** A database without active administrator puts the application in maintenance. */
  @Test
  void noActiveAdministrator() {
    when(configurationRepository.isDatabaseInitialized()).thenReturn(true);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(false);

    assertMaintenance(request(CLOSED_PATH));
  }

  /** A database that cannot be read puts the application in maintenance. */
  @Test
  void unreadableDatabase() {
    when(configurationRepository.isDatabaseInitialized()).thenThrow(new IllegalStateException("unreachable"));

    assertMaintenance(request(CLOSED_PATH));
  }

  /**
   * During the maintenance, the open paths still go to Play.
   *
   * @param path an open path.
   */
  @ParameterizedTest
  @ValueSource(strings = {"/maintenance", "/status", "/auth/signin", "/assets/main.css", "/robots.txt"})
  void openPathsDuringMaintenance(final String path) {
    final Http.Request request = request(path);
    when(configurationRepository.isDatabaseInitialized()).thenReturn(false);
    when(accountsRepository.hasActiveAdministrator()).thenReturn(true);
    playAnswers(request);

    assertSame(playHandler, handler.handlerForRequest(request).getHandler());
  }

}
