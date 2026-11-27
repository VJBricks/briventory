package services.security;

import models.Account;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import play.mvc.Http;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * {@code SecurityLogger} is the only way to write a line of the security log ({@code SECURITY.md}, §1.2): a fluent
 * builder whose closed vocabulary ({@link SecurityEventCode}, {@link SecurityLogLevel}, {@link SecurityLogKey}) keeps
 * the lines parseable and free of personal data.
 * <pre>{@code
 * securityLogger.event()
 *               .code(SecurityEventCode.AUTH_SIGNIN_FAIL)
 *               .level(SecurityLogLevel.WARN)
 *               .request(request)
 *               .account(account)
 *               .attribute(SecurityLogKey.REASON, "wrong_password")
 *               .emit();
 * }</pre>
 * The lines are written on the SLF4J logger {@value #LOGGER_NAME}, which {@code conf/logback.xml} routes to the file of
 * the security log; writing the prefix {@link SecurityLogLine#PREFIX} by hand elsewhere is refused by Checkstyle.
 */
@Singleton
public final class SecurityLogger {

  /** The name of the SLF4J logger of the security log. */
  public static final String LOGGER_NAME = "security";

  /** The prefix of the identity of an account. */
  private static final String ACCOUNT_IDENTITY = "account:";

  /** The SLF4J logger the lines are written on. */
  private final Logger logger;

  /** Creates the {@link SecurityLogger} of the application, writing on the logger {@value #LOGGER_NAME}. */
  @Inject
  public SecurityLogger() {
    this(LoggerFactory.getLogger(LOGGER_NAME));
  }

  /**
   * Creates a {@link SecurityLogger} writing on the given logger.
   *
   * @param logger the SLF4J logger.
   */
  SecurityLogger(final Logger logger) {
    this.logger = logger;
  }

  /**
   * Starts a new line.
   *
   * @return the builder of the line.
   */
  public Event event() {
    return new Event();
  }

  /**
   * Returns the identity of an account, as written in the attribute {@link SecurityLogKey#IDENTITY}.
   *
   * @param account the account.
   *
   * @return {@code account:<id>}.
   */
  public static String identity(final Account account) {
    return ACCOUNT_IDENTITY + account.getId();
  }

  /**
   * {@code Event} builds one line of the security log. The code, the level and the source are mandatory:
   * {@link #emit()} refuses a line without them.
   */
  public final class Event {

    /** The event code. */
    private SecurityEventCode code;

    /** The severity. */
    private SecurityLogLevel level;

    /** The client address. */
    private String source;

    /** The attributes. */
    private final Map<SecurityLogKey, String> attributes = new EnumMap<>(SecurityLogKey.class);

    /** Created by {@link SecurityLogger#event()} only. */
    private Event() {
    }

    /**
     * Sets the event code.
     *
     * @param eventCode the event code.
     *
     * @return this builder.
     */
    public Event code(final SecurityEventCode eventCode) {
      this.code = eventCode;
      return this;
    }

    /**
     * Sets the severity.
     *
     * @param severity the severity.
     *
     * @return this builder.
     */
    public Event level(final SecurityLogLevel severity) {
      this.level = severity;
      return this;
    }

    /**
     * Sets the source: the client address.
     *
     * @param address the client address.
     *
     * @return this builder.
     */
    public Event source(final String address) {
      this.source = address;
      return this;
    }

    /**
     * Takes the source, the method and the path (without its query string) of a request. Until an account is given
     * ({@link #account(Account)}), the identity is the client address.
     *
     * @param request the request.
     *
     * @return this builder.
     */
    public Event request(final Http.RequestHeader request) {
      source(request.remoteAddress());
      attributes.putIfAbsent(SecurityLogKey.IDENTITY, request.remoteAddress());
      attributes.put(SecurityLogKey.METHOD, request.method());
      attributes.put(SecurityLogKey.PATH, request.path());
      return this;
    }

    /**
     * Sets the identity to an account.
     *
     * @param account the account.
     *
     * @return this builder.
     */
    public Event account(final Account account) {
      attributes.put(SecurityLogKey.IDENTITY, identity(account));
      return this;
    }

    /**
     * Sets an attribute.
     *
     * @param key   the key, from the closed set.
     * @param value the value; spaces and pipes are replaced by {@code _}.
     *
     * @return this builder.
     */
    public Event attribute(final SecurityLogKey key, final String value) {
      attributes.put(key, value);
      return this;
    }

    /**
     * Writes the line.
     *
     * @return the line written.
     *
     * @throws IllegalStateException if the code, the level or the source is missing.
     */
    public SecurityLogLine emit() {
      if (code == null || level == null || source == null) {
        throw new IllegalStateException("A security line needs a code, a level and a source");
      }
      final SecurityLogLine line = new SecurityLogLine(level, source, code, attributes);
      write(line);
      return line;
    }

    /**
     * Writes a line on the logger, at the SLF4J level matching its severity.
     *
     * @param line the line.
     */
    private void write(final SecurityLogLine line) {
      final Consumer<String> sink = switch (line.level()) {
        case INFO -> logger::info;
        case WARN -> logger::warn;
        case ERROR, CRIT -> logger::error;
      };
      sink.accept(line.format());
    }

  }

}
