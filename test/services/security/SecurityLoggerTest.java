package services.security;

import models.Account;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.Logger;
import play.mvc.Http;
import play.test.Helpers;

import java.util.List;
import java.util.Optional;

/**
 * Unit tests of {@link SecurityLogger}, the DSL of the security log ({@code SECURITY.md}, §1.2): the builder refuses an
 * incomplete line, takes the attributes of a request and the identity of an account, and writes the line on the SLF4J
 * level of its severity. The SLF4J logger and the account are mocks (Mockito): neither the application nor the
 * database is used.
 */
@DisplayName("SecurityLogger")
class SecurityLoggerTest {

  /** The client address of the requests. */
  private static final String SOURCE = "198.51.100.7";

  /** The id of the mocked account. */
  private static final long ACCOUNT_ID = 42L;

  /** A line without code, level or source is refused. */
  @Test
  @DisplayName("refuses an incomplete line")
  void testIncompleteLine() {
    final Logger logger = Mockito.mock(Logger.class);
    final SecurityLogger securityLogger = new SecurityLogger(logger);

    Assertions.assertThrows(IllegalStateException.class, () -> securityLogger.event()
        .level(SecurityLogLevel.INFO).source(SOURCE).emit());
    Assertions.assertThrows(IllegalStateException.class, () -> securityLogger.event()
        .code(SecurityEventCode.AUTH_SIGNOUT).source(SOURCE).emit());
    Assertions.assertThrows(IllegalStateException.class, () -> securityLogger.event()
        .code(SecurityEventCode.AUTH_SIGNOUT).level(SecurityLogLevel.INFO).emit());
    Mockito.verifyNoInteractions(logger);
  }

  /**
   * A request gives the source, the identity (its client address), the method and the path without the query string;
   * an account then replaces the identity by {@code account:<id>}.
   */
  @Test
  @DisplayName("takes the request and the account")
  void testRequestAndAccount() {
    final SecurityLogger securityLogger = new SecurityLogger(Mockito.mock(Logger.class));
    final Http.Request request = new Http.RequestBuilder().method(Helpers.POST).uri("/auth/signin?redirectUrl=%2F")
                                                          .remoteAddress(SOURCE).build();
    final Account account = Mockito.mock(Account.class);
    Mockito.when(account.getId()).thenReturn(ACCOUNT_ID);

    final SecurityLogLine anonymous = securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_FAIL)
                                                    .level(SecurityLogLevel.WARN).request(request).emit();
    final SecurityLogLine signedIn = securityLogger.event().code(SecurityEventCode.AUTH_SIGNIN_SUCCESS)
                                                   .level(SecurityLogLevel.INFO).request(request).account(account)
                                                   .emit();

    Assertions.assertEquals(SOURCE, anonymous.source());
    Assertions.assertEquals(Optional.of(SOURCE), anonymous.attribute(SecurityLogKey.IDENTITY));
    Assertions.assertEquals(Optional.of("POST"), anonymous.attribute(SecurityLogKey.METHOD));
    Assertions.assertEquals(Optional.of("/auth/signin"), anonymous.attribute(SecurityLogKey.PATH));
    Assertions.assertEquals(Optional.of("account:42"), signedIn.attribute(SecurityLogKey.IDENTITY));
    Assertions.assertEquals("account:42", SecurityLogger.identity(account));
  }

  /** Each severity is written on its SLF4J level: INFO on info, WARN on warn, ERROR and CRIT on error. */
  @Test
  @DisplayName("writes each severity on its SLF4J level")
  void testLevels() {
    final Logger logger = Mockito.mock(Logger.class);
    final SecurityLogger securityLogger = new SecurityLogger(logger);

    final String info = emit(securityLogger, SecurityLogLevel.INFO);
    final String warn = emit(securityLogger, SecurityLogLevel.WARN);
    final String error = emit(securityLogger, SecurityLogLevel.ERROR);
    final String crit = emit(securityLogger, SecurityLogLevel.CRIT);

    Mockito.verify(logger).info(info);
    Mockito.verify(logger).warn(warn);
    Mockito.verify(logger).error(error);
    Mockito.verify(logger).error(crit);
  }

  /** The logger of the application is the SLF4J logger {@value SecurityLogger#LOGGER_NAME}. */
  @Test
  @DisplayName("writes on the logger named security")
  void testDefaultLogger() {
    final SecurityLogRecorder recorder = SecurityLogRecorder.attach();
    final String source = "198.51.100.8";

    new SecurityLogger().event().code(SecurityEventCode.AUTH_SIGNOUT).level(SecurityLogLevel.INFO).source(source)
                        .emit();

    Assertions.assertEquals(List.of(SecurityEventCode.AUTH_SIGNOUT), recorder.codes(source));
  }

  /**
   * Writes a line of the given severity.
   *
   * @param securityLogger the logger under test.
   * @param level          the severity.
   *
   * @return the formatted line.
   */
  private static String emit(final SecurityLogger securityLogger, final SecurityLogLevel level) {
    return securityLogger.event().code(SecurityEventCode.CSRF_REJECTED).level(level).source(SOURCE)
                         .attribute(SecurityLogKey.REASON, level.name()).emit().format();
  }

}
