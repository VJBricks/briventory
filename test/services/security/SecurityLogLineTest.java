package services.security;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Unit tests of {@link SecurityLogLine}, the contract of the security log ({@code SECURITY.md}, §1.1): its format and
 * its parsing are inverse of each other for every event code and every level, values are made safe for the line, and a
 * reader ignores what it does not know. They need neither the application nor the database.
 */
@DisplayName("SecurityLogLine")
class SecurityLogLineTest {

  /** The client address of the lines. */
  private static final String SOURCE = "192.0.2.10";

  /**
   * Builds the attributes of a line carrying every key.
   *
   * @return the attributes.
   */
  private static Map<SecurityLogKey, String> everyAttribute() {
    final Map<SecurityLogKey, String> attributes = new EnumMap<>(SecurityLogKey.class);
    attributes.put(SecurityLogKey.IDENTITY, "account:42");
    attributes.put(SecurityLogKey.METHOD, "POST");
    attributes.put(SecurityLogKey.PATH, "/auth/signin");
    attributes.put(SecurityLogKey.SERVICE, "bricklink");
    attributes.put(SecurityLogKey.REASON, "wrong_password");
    return attributes;
  }

  /**
   * For every event code, parsing the formatted line gives the line back.
   *
   * @param code the event code.
   */
  @ParameterizedTest(name = "{0}")
  @EnumSource(SecurityEventCode.class)
  @DisplayName("format and parse are inverse for every event code")
  void testRoundTripCodes(final SecurityEventCode code) {
    final SecurityLogLine line = new SecurityLogLine(SecurityLogLevel.WARN, SOURCE, code, everyAttribute());

    Assertions.assertEquals(Optional.of(line), SecurityLogLine.parse(line.format()));
  }

  /**
   * For every level, parsing the formatted line gives the line back, also without attributes.
   *
   * @param level the level.
   */
  @ParameterizedTest(name = "{0}")
  @EnumSource(SecurityLogLevel.class)
  @DisplayName("format and parse are inverse for every level")
  void testRoundTripLevels(final SecurityLogLevel level) {
    final SecurityLogLine line = new SecurityLogLine(level, SOURCE, SecurityEventCode.AUTH_SIGNOUT, Map.of());

    Assertions.assertEquals(Optional.of(line), SecurityLogLine.parse(line.format()));
  }

  /** The canonical shape: prefix, level, source, code, then the attributes in the order of {@link SecurityLogKey}. */
  @Test
  @DisplayName("is written in its canonical shape")
  void testFormat() {
    final Map<SecurityLogKey, String> attributes = new EnumMap<>(SecurityLogKey.class);
    attributes.put(SecurityLogKey.REASON, "unknown_account");
    attributes.put(SecurityLogKey.IDENTITY, SOURCE);
    final SecurityLogLine line = new SecurityLogLine(SecurityLogLevel.WARN, SOURCE,
                                                     SecurityEventCode.AUTH_SIGNIN_FAIL, attributes);

    Assertions.assertEquals("BRIVENTORY_SECURITY | WARN | 192.0.2.10 | AUTH_SIGNIN_FAIL | identity=192.0.2.10"
                                + " reason=unknown_account", line.format());
  }

  /** Spaces and pipes, which structure the line, are replaced in the values and the source; an empty value too. */
  @Test
  @DisplayName("makes the values safe for the line")
  void testSanitize() {
    final SecurityLogLine line = new SecurityLogLine(SecurityLogLevel.INFO, "a b|c", SecurityEventCode.AUTH_SIGNOUT,
                                                     Map.of(SecurityLogKey.PATH, "/x y|z",
                                                            SecurityLogKey.REASON, ""));

    Assertions.assertEquals("a_b_c", line.source());
    Assertions.assertEquals(Optional.of("/x_y_z"), line.attribute(SecurityLogKey.PATH));
    Assertions.assertEquals(Optional.of("_"), line.attribute(SecurityLogKey.REASON));
    Assertions.assertEquals(Optional.of(line), SecurityLogLine.parse(line.format()));
  }

  /** The line is found wherever logback wrote it in the raw line, after the date for instance. */
  @Test
  @DisplayName("is parsed after a decoration of logback")
  void testParseDecorated() {
    final String raw = "2026-11-22 10:00:00,000 BRIVENTORY_SECURITY | INFO | 192.0.2.10 | AUTH_SIGNOUT | ";

    Assertions.assertEquals(Optional.of(SecurityEventCode.AUTH_SIGNOUT),
                            SecurityLogLine.parse(raw).map(SecurityLogLine::code));
  }

  /** An unknown key is ignored; an unknown code or level, a truncated line or another line is no security line. */
  @Test
  @DisplayName("ignores what it does not know")
  void testParseUnknown() {
    final Optional<SecurityLogLine> withUnknownKey =
        SecurityLogLine.parse("BRIVENTORY_SECURITY | INFO | h | AUTH_SIGNOUT | colour=red identity=account:1 bare");

    Assertions.assertEquals(Map.of(SecurityLogKey.IDENTITY, "account:1"),
                            withUnknownKey.map(SecurityLogLine::attributes).orElseThrow());
    Assertions.assertTrue(SecurityLogLine.parse("BRIVENTORY_SECURITY | INFO | h | NEW_EVENT | ").isEmpty());
    Assertions.assertTrue(SecurityLogLine.parse("BRIVENTORY_SECURITY | DEBUG | h | AUTH_SIGNOUT | ").isEmpty());
    Assertions.assertTrue(SecurityLogLine.parse("BRIVENTORY_SECURITY | INFO | h").isEmpty());
    Assertions.assertTrue(SecurityLogLine.parse("an application line").isEmpty());
    Assertions.assertTrue(SecurityLogLine.parse(null).isEmpty());
  }

  /**
   * Every key is written as its documented name, and is found back from it; an unknown name finds nothing.
   *
   * @param key the key.
   */
  @ParameterizedTest(name = "{0}")
  @EnumSource(SecurityLogKey.class)
  @DisplayName("finds every key from its name")
  void testKeys(final SecurityLogKey key) {
    Assertions.assertEquals(key, SecurityLogKey.fromKey(key.key()));
    Assertions.assertNull(SecurityLogKey.fromKey("unknown"));
  }

}
