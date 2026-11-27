package jupiter;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code J5Shutdown} starts the shared Play application before the first test class, and stops it once every test
 * has run. It is registered automatically (see {@code META-INF/services/org.junit.jupiter.api.extension.Extension} and
 * {@code junit-platform.properties}).
 * <p>
 * sbt's JUnit runner launches every test class as a test plan of its own, so the end of a plan is not the end of the
 * tests: the application is stopped by a shutdown hook of the forked test JVM ({@code Test / fork} of
 * {@code build.sbt}), which ends once every test class has run.
 */
public final class J5Shutdown implements BeforeAllCallback {
  /** {@code true} once the application has been started, the test classes running concurrently. */
  private static final AtomicBoolean STARTED = new AtomicBoolean(false);

  /**
   * Starts the shared application before the first test class, and registers the shutdown hook that stops it.
   *
   * @param context the context of the test class, unused.
   */
  @Override
  public void beforeAll(final ExtensionContext context) {
    if (STARTED.compareAndSet(false, true)) {
      ApplicationHandler.getInstance().startApplication();
      Runtime.getRuntime().addShutdownHook(
          Thread.ofPlatform().name("application-shutdown").unstarted(J5Shutdown::stopApplication));
    }
  }

  /** Stops the shared application, at the end of the test JVM. */
  private static void stopApplication() {
    ApplicationHandler.getInstance().stopApplication();
  }

}
