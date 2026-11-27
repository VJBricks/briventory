package jupiter;

import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@code ApplicationHandler} holds the single Play {@link Application} shared by every test class, so that it is built
 * (and connected to the PostgreSQL database of the test configuration) only once. The accesses to the application are
 * synchronized, the tests being able to run concurrently, and a reference counter decides when the application is
 * really started and stopped.
 */
public final class ApplicationHandler {
  /** The single instance, created lazily by {@link #getInstance()}. */
  private static ApplicationHandler singletonInstance;

  /**
   * Returns the single {@link ApplicationHandler}, creating it (and therefore building the application) on the first
   * call.
   *
   * @return the single {@link ApplicationHandler}.
   */
  static synchronized ApplicationHandler getInstance() {
    if (singletonInstance == null) {
      singletonInstance = new ApplicationHandler();
    }
    return singletonInstance;
  }

  /** The Play {@link Application} shared by the tests; it also serves as lock for its accesses. */
  private Application application;

  /**
   * The amount of users of the application: it is started when the first one registers, and stopped when the last one
   * unregisters.
   */
  private final AtomicInteger applicationReferenceCounter;

  /** Builds the Play application with the default Guice modules and the test configuration, without starting it. */
  private ApplicationHandler() {
    applicationReferenceCounter = new AtomicInteger(0);
    application = new GuiceApplicationBuilder()
        /*.load(
            new play.api.inject.BuiltinModule(),
            new play.inject.BuiltInModule(),
            new play.api.i18n.I18nModule(),
            new play.api.db.DBModule(),
            new play.db.DBModule(),
            new play.api.db.HikariCPModule(),
            new play.api.mvc.CookiesModule(),
            new play.data.FormFactoryModule(),
            new play.data.FormFactoryModule(),
            new play.data.validation.ValidatorsModule(),
            new AssetsModule(),
            new CSRFModule(),
            new AllowedHostsModule())*/
        /*.withConfigLoader(
            environment -> ConfigFactory.load(environment.classLoader()))*/
        /*.in(Mode.DEV)*/
        /*.load(
            new play.api.inject.BuiltinModule(),
            new play.inject.BuiltInModule(),
            new play.api.i18n.I18nModule(),
            new play.api.db.DBModule(),
            new play.db.DBModule(),
            new play.db.jpa.JPAModule(),
            new play.api.db.HikariCPModule(),
            new play.api.mvc.CookiesModule(),
            new play.data.FormFactoryModule(),
            new play.data.FormFactoryModule(),
            new play.data.validation.ValidatorsModule(),
            new AssetsModule())
        .in(Mode.DEV)
        .withConfigLoader(env -> ConfigFactory.load(env.classLoader()))*/
        .build();
  }

  /**
   * Gives the shared application, started by {@link J5Shutdown} before the first test class, to the tests that serve
   * it over HTTP (the browser tests of {@code test/ui}).
   *
   * @return the shared Play {@link Application}.
   */
  public static Application sharedApplication() {
    return getInstance().application;
  }

  /**
   * Returns an instance provided by the injector of the application.
   *
   * @param injectedType the class of the instance to provide.
   * @param <T> the type of the instance to provide.
   *
   * @return the instance provided by the injector.
   */
  <T> T getByInjection(final Class<T> injectedType) {
    synchronized (application) {
      return application.injector().instanceOf(injectedType);
    }
  }

  /**
   * Routes a request through the application, as the HTTP server would.
   *
   * @param requestBuilder the {@link Http.RequestBuilder} describing the request.
   *
   * @return the {@link Result} produced by the application.
   */
  Result getResult(final Http.RequestBuilder requestBuilder) {
    synchronized (application) {
      return Helpers.route(application, requestBuilder);
    }
  }

  /** Registers a user of the application, starting it if it is the first one. */
  void startApplication() {
    synchronized (application) {
      final int count = applicationReferenceCounter.getAndIncrement();
      if (count == 0) {
        Helpers.start(application);
      }
    }
  }

  /** Unregisters a user of the application, stopping it if it was the last one. */
  void stopApplication() {
    synchronized (application) {
      final int count = applicationReferenceCounter.decrementAndGet();
      if (count == 0) {
        Helpers.stop(application);
      }
    }
  }

}
