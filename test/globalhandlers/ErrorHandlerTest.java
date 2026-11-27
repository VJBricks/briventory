package globalhandlers;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.api.PlayException;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;

import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link ErrorHandler}: in production, a server error is answered by a plain text {@code 500} giving the
 * message of the exception. The handler is created by the injector of the shared Play application
 * ({@link J5WithApplication}); nothing is read from the database.
 */
@DisplayName("ErrorHandler")
class ErrorHandlerTest extends J5WithApplication {

  /**
   * A server error, in production, gives a {@code 500} with the message of the exception.
   *
   * @throws ExecutionException if the result cannot be obtained.
   * @throws InterruptedException if the wait for the result is interrupted.
   */
  @Test
  void productionServerError() throws ExecutionException, InterruptedException {
    final Result result = instanceOf(ErrorHandler.class)
        .onProdServerError(Helpers.fakeRequest().build(), new PlayException("Failure", "Something broke"))
        .toCompletableFuture().get();

    assertEquals(Http.Status.INTERNAL_SERVER_ERROR, result.status());
    assertTrue(Helpers.contentAsString(result).startsWith("A server error occurred: "), "the message is given");
  }

}
