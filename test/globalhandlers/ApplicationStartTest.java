package globalhandlers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import play.db.DBApi;
import play.inject.ApplicationLifecycle;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletionStage;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Unit test of {@link ApplicationStart}, which is not enabled yet: its stop hook shuts the databases down. The
 * lifecycle and the database API are Mockito mocks: no application is needed.
 */
@DisplayName("ApplicationStart")
class ApplicationStartTest {

  /**
   * The stop hook registered at the creation shuts the databases down.
   *
   * @throws Exception if the hook fails.
   */
  @Test
  void stopHookShutsTheDatabasesDown() throws Exception {
    final ApplicationLifecycle lifecycle = mock(ApplicationLifecycle.class);
    final DBApi dbApi = mock(DBApi.class);
    @SuppressWarnings("unchecked")
    final ArgumentCaptor<Callable<? extends CompletionStage<?>>> hook = ArgumentCaptor.forClass(Callable.class);

    new ApplicationStart(lifecycle, dbApi);
    verify(lifecycle).addStopHook(hook.capture());
    hook.getValue().call();

    verify(dbApi).shutdown();
  }

}
