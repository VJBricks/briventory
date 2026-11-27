package jupiter;

import play.mvc.Http;
import play.mvc.Result;

/**
 * {@code J5WithApplication} is the base class of the tests needing the Play application: it gives access to the
 * injector and to the router of the application shared by every test class (see {@link ApplicationHandler}). Since the
 * application connects to the PostgreSQL database of the test configuration, the subclasses need that database to be
 * running.
 */
public class J5WithApplication {

  /**
   * Provides an instance from the application.
   *
   * @param clazz the type's class.
   * @param <T> the type to return, using `app.injector.instanceOf`
   *
   * @return an instance of type T.
   */
  protected <T> T instanceOf(final Class<T> clazz) {
    return ApplicationHandler.getInstance().getByInjection(clazz);
  }

  /**
   * Routes a request through the shared application, as the HTTP server would. Subclasses use it as is, it is not
   * meant to be overridden.
   *
   * @param requestBuilder the {@link Http.RequestBuilder} describing the request.
   *
   * @return the {@link Result} produced by the application.
   */
  protected Result resultFrom(final Http.RequestBuilder requestBuilder) {
    return ApplicationHandler.getInstance().getResult(requestBuilder);
  }

}
