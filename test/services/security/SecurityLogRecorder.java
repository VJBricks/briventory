package services.security;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * {@code SecurityLogRecorder} records the lines written on the logger of the security log
 * ({@value SecurityLogger#LOGGER_NAME}) while the tests run, so that a test can assert which events an action wrote.
 * The tests running concurrently, each one gives its requests a client address of its own and reads only the lines of
 * that source ({@link #lines(String)}).
 */
public final class SecurityLogRecorder extends AppenderBase<ILoggingEvent> {

  /** The single recorder, attached once to the logger. */
  private static final SecurityLogRecorder INSTANCE = new SecurityLogRecorder();

  /** The messages recorded, from every thread. */
  private final Queue<String> messages = new ConcurrentLinkedQueue<>();

  /** Created once, by {@link #INSTANCE}. */
  private SecurityLogRecorder() {
  }

  /**
   * Returns the recorder, attaching it to the logger of the security log on the first call. The logger is set to the
   * level {@code INFO}, as {@code conf/logback.xml} sets it, whatever the logging configuration of the tests.
   *
   * @return the recorder.
   */
  public static synchronized SecurityLogRecorder attach() {
    if (!INSTANCE.isStarted()) {
      final Logger logger = (Logger) LoggerFactory.getLogger(SecurityLogger.LOGGER_NAME);
      logger.setLevel(Level.INFO);
      INSTANCE.setContext(logger.getLoggerContext());
      INSTANCE.start();
      logger.addAppender(INSTANCE);
    }
    return INSTANCE;
  }

  /**
   * Records a line.
   *
   * @param event the logging event.
   */
  @Override
  protected void append(final ILoggingEvent event) {
    messages.add(event.getFormattedMessage());
  }

  /**
   * Returns the lines recorded for a client address.
   *
   * @param source the client address of the requests of the calling test.
   *
   * @return the parsed lines of that source, in the order they were written.
   */
  public List<SecurityLogLine> lines(final String source) {
    return messages.stream()
        .map(SecurityLogLine::parse)
        .flatMap(Optional::stream)
        .filter(line -> line.source().equals(source))
        .toList();
  }

  /**
   * Returns the codes of the lines recorded for a client address.
   *
   * @param source the client address of the requests of the calling test.
   *
   * @return the codes, in the order they were written.
   */
  public List<SecurityEventCode> codes(final String source) {
    return lines(source).stream().map(SecurityLogLine::code).toList();
  }

}
