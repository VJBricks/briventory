package services.security;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * {@code SecurityLogLine} is one line of the security log, in its canonical shape ({@code SECURITY.md}, §1.1):
 * <pre>BRIVENTORY_SECURITY | LEVEL | SRC_IP | EVENT | key1=value1 key2=value2 …</pre>
 * It is both what {@link SecurityLogger} writes and what a reader parses back: {@link #format()} and
 * {@link #parse(String)} are inverse of each other, which the tests assert for every event code. A value holds neither
 * space nor pipe (they are replaced by {@code _}); a reader ignores an unknown key, and refuses a line whose level or
 * code it does not know, without failing.
 *
 * @param level      the severity.
 * @param source     the client address of the request.
 * @param code       the event code.
 * @param attributes the attributes, kept in the order of {@link SecurityLogKey}.
 */
public record SecurityLogLine(SecurityLogLevel level,
                              String source,
                              SecurityEventCode code,
                              Map<SecurityLogKey, String> attributes) {

  /** The prefix anchoring every line, whatever logback writes before it. */
  public static final String PREFIX = "BRIVENTORY_SECURITY";

  /** The separator of the positional fields. */
  private static final String SEPARATOR = " | ";

  /** The separator of a key and its value. */
  private static final String KEY_VALUE_SEPARATOR = "=";

  /** The number of positional fields, the attributes being the last one. */
  private static final int FIELDS = 5;

  /** The index of the level among the fields. */
  private static final int LEVEL_FIELD = 1;

  /** The index of the source among the fields. */
  private static final int SOURCE_FIELD = 2;

  /** The index of the code among the fields. */
  private static final int CODE_FIELD = 3;

  /** The index of the attributes among the fields. */
  private static final int ATTRIBUTES_FIELD = 4;

  /** The characters a value may not hold, because they structure the line: any space, and the pipe. */
  private static final Pattern FORBIDDEN_IN_VALUE = Pattern.compile("[\\s|]+", Pattern.UNICODE_CHARACTER_CLASS);

  /** The character replacing the forbidden ones. */
  private static final String REPLACEMENT = "_";

  /** The separator of the attributes. */
  private static final String ATTRIBUTE_SEPARATOR = " ";

  /**
   * Creates a new {@link SecurityLogLine}, its source and values made safe for the line, its attributes copied into an
   * immutable map ordered as {@link SecurityLogKey}.
   *
   * @param level      the severity.
   * @param source     the client address of the request.
   * @param code       the event code.
   * @param attributes the attributes.
   */
  public SecurityLogLine {
    final Map<SecurityLogKey, String> ordered = new EnumMap<>(SecurityLogKey.class);
    attributes.forEach((key, value) -> ordered.put(key, sanitize(value)));
    attributes = Collections.unmodifiableMap(ordered);
    source = sanitize(source);
  }

  /**
   * Makes a value safe for the line: spaces and pipes, which structure it, are replaced by {@code _}; an empty value
   * becomes {@code _}, so that every field keeps a content.
   *
   * @param value the raw value, possibly {@code null}.
   *
   * @return the safe value.
   */
  static String sanitize(final String value) {
    final String safe = FORBIDDEN_IN_VALUE.matcher(String.valueOf(value)).replaceAll(REPLACEMENT);
    return safe.isEmpty() ? REPLACEMENT : safe;
  }

  /**
   * Returns the line in its canonical shape, without any decoration of logback.
   *
   * @return the line.
   */
  public String format() {
    final StringBuilder line = new StringBuilder(PREFIX).append(SEPARATOR)
        .append(level.name()).append(SEPARATOR)
        .append(source).append(SEPARATOR)
        .append(code.name()).append(SEPARATOR);
    final StringBuilder values = new StringBuilder();
    attributes.forEach((key, value) -> {
      if (!values.isEmpty()) {
        values.append(ATTRIBUTE_SEPARATOR);
      }
      values.append(key.key()).append(KEY_VALUE_SEPARATOR).append(value);
    });
    return line.append(values).toString();
  }

  /**
   * Parses a line of the log file, wherever its prefix stands in it.
   *
   * @param raw the raw line, as logback wrote it.
   *
   * @return the {@link SecurityLogLine}, or an empty {@link Optional} if the line is not a security line, or names a
   * level or a code this version does not know.
   */
  public static Optional<SecurityLogLine> parse(final String raw) {
    if (raw == null) {
      return Optional.empty();
    }
    final int start = raw.indexOf(PREFIX + SEPARATOR);
    if (start < 0) {
      return Optional.empty();
    }
    final String[] fields = raw.substring(start).split(Pattern.quote(SEPARATOR), FIELDS);
    if (fields.length != FIELDS) {
      return Optional.empty();
    }
    try {
      final SecurityLogLevel level = SecurityLogLevel.valueOf(fields[LEVEL_FIELD]);
      final SecurityEventCode code = SecurityEventCode.valueOf(fields[CODE_FIELD]);
      return Optional.of(new SecurityLogLine(level, fields[SOURCE_FIELD], code,
                                             parseAttributes(fields[ATTRIBUTES_FIELD])));
    } catch (IllegalArgumentException _) {
      return Optional.empty();
    }
  }

  /**
   * Parses the attributes of a line, ignoring the tokens that are not {@code key=value} with a known key.
   *
   * @param field the attributes field.
   *
   * @return the attributes.
   */
  private static Map<SecurityLogKey, String> parseAttributes(final String field) {
    final Map<SecurityLogKey, String> attributes = new EnumMap<>(SecurityLogKey.class);
    for (final String token : field.strip().split(ATTRIBUTE_SEPARATOR)) {
      final int separator = token.indexOf(KEY_VALUE_SEPARATOR);
      if (separator <= 0) {
        continue;
      }
      final SecurityLogKey key = SecurityLogKey.fromKey(token.substring(0, separator));
      if (key != null) {
        attributes.put(key, token.substring(separator + 1));
      }
    }
    return attributes;
  }

  /**
   * Returns an attribute of the line.
   *
   * @param key the key.
   *
   * @return the value, or an empty {@link Optional} if the line does not carry the key.
   */
  public Optional<String> attribute(final SecurityLogKey key) {
    return Optional.ofNullable(attributes.get(key));
  }

}
