package services.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link SignInThrottle}, on a clock the tests move forward: the free failures, the refusal and its
 * doubling delay, the reset by a successful sign-in, the throttling of a client address whatever the account, and
 * the forgetting of old failures. No application and no database are needed.
 */
@DisplayName("SignInThrottle")
class SignInThrottleTest {

  /** The e-mail address of the tests. */
  private static final String EMAIL = "Throttle@Example.org";
  /** The client address of the tests. */
  private static final String ADDRESS = "198.51.100.7";
  /** Another client address. */
  private static final String OTHER_ADDRESS = "198.51.100.8";
  /** The failures causing a refusal longer than the window: {@code FIRST_DELAY * 2^4}, sixteen minutes. */
  private static final int LONG_REFUSAL_FAILURES = SignInThrottle.MAX_FAILURES + 4;
  /** The refusal caused by {@link #LONG_REFUSAL_FAILURES}. */
  private static final Duration LONG_REFUSAL = Duration.ofMinutes(16);
  /** A small step of time, below every delay of the throttle. */
  private static final Duration SECOND = Duration.ofSeconds(1);

  /** The clock of the throttle, moved by the tests. */
  private MovableClock clock;
  /** The throttle under test. */
  private SignInThrottle throttle;

  /** A {@link Clock} whose instant the tests move forward. */
  private static final class MovableClock extends Clock {
    /** The current instant. */
    private Instant now = Instant.parse("2026-11-22T12:00:00Z");

    /**
     * Moves the clock forward.
     *
     * @param duration the duration to add.
     */
    void advance(final Duration duration) {
      now = now.plus(duration);
    }

    /** {@inheritDoc} */
    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    /** {@inheritDoc} */
    @Override
    public Clock withZone(final ZoneId zone) {
      return this;
    }

    /** {@inheritDoc} */
    @Override
    public Instant instant() {
      return now;
    }
  }

  /** Creates the throttle on a fresh clock. */
  @BeforeEach
  void setUp() {
    clock = new MovableClock();
    throttle = new SignInThrottle(clock);
  }

  /**
   * Records failures of the account of the tests from the given address.
   *
   * @param count   the number of failures.
   * @param address the client address.
   */
  private void fail(final int count, final String address) {
    for (int i = 0; i < count; i++) {
      throttle.recordFailure(EMAIL, address);
    }
  }

  /** Below the allowed number of failures, nothing is refused. */
  @Test
  @DisplayName("The first failures are free")
  void testFreeFailures() {
    fail(SignInThrottle.MAX_FAILURES - 1, ADDRESS);
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** Reaching the allowed number of failures refuses the next attempts for the first delay, then lets them through. */
  @Test
  @DisplayName("Too many failures refuse the sign-in for a while")
  void testRefusedForTheFirstDelay() {
    fail(SignInThrottle.MAX_FAILURES, ADDRESS);
    assertTrue(throttle.isThrottled(EMAIL, ADDRESS));
    clock.advance(SignInThrottle.FIRST_DELAY.minus(SECOND));
    assertTrue(throttle.isThrottled(EMAIL, ADDRESS));
    clock.advance(SECOND);
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** Each failure after the refusal doubles the delay. */
  @Test
  @DisplayName("Each further failure doubles the delay")
  void testDelayDoubles() {
    fail(SignInThrottle.MAX_FAILURES, ADDRESS);
    clock.advance(SignInThrottle.FIRST_DELAY);
    fail(1, ADDRESS);
    clock.advance(SignInThrottle.FIRST_DELAY.multipliedBy(2).minus(SECOND));
    assertTrue(throttle.isThrottled(EMAIL, ADDRESS));
    clock.advance(SECOND);
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** The delay never exceeds its maximum. */
  @Test
  @DisplayName("The delay is capped")
  void testDelayIsCapped() {
    final int many = 30;
    fail(SignInThrottle.MAX_FAILURES + many, ADDRESS);
    assertEquals(SignInThrottle.MAX_DELAY, throttle.remainingDelay(EMAIL, ADDRESS));
  }

  /** A successful sign-in forgets the failures of the account. */
  @Test
  @DisplayName("A success resets the account")
  void testSuccessResetsTheAccount() {
    fail(SignInThrottle.MAX_FAILURES - 1, OTHER_ADDRESS);
    throttle.recordSuccess(EMAIL);
    fail(1, ADDRESS);
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** The failures of a client address throttle it whatever the account it tries, and the account from elsewhere. */
  @Test
  @DisplayName("Address and account are throttled separately")
  void testAddressAndAccount() {
    fail(SignInThrottle.MAX_FAILURES, ADDRESS);
    assertTrue(throttle.isThrottled("someone.else@example.org", ADDRESS), "the address is throttled");
    assertTrue(throttle.isThrottled(EMAIL, OTHER_ADDRESS), "the account is throttled");
    assertFalse(throttle.isThrottled("someone.else@example.org", OTHER_ADDRESS));
  }

  /** The e-mail address is compared without case nor surrounding spaces. */
  @Test
  @DisplayName("The e-mail address is normalised")
  void testEmailIsNormalised() {
    fail(SignInThrottle.MAX_FAILURES, ADDRESS);
    assertTrue(throttle.isThrottled("  throttle@example.ORG ", OTHER_ADDRESS));
  }

  /** Failures older than the window are forgotten. */
  @Test
  @DisplayName("Old failures are forgotten")
  void testOldFailuresAreForgotten() {
    fail(SignInThrottle.MAX_FAILURES - 1, ADDRESS);
    clock.advance(SignInThrottle.WINDOW);
    fail(1, ADDRESS);
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** A {@code null} e-mail address or client address is accepted and throttles nothing it does not know. */
  @Test
  @DisplayName("Missing values are tolerated")
  void testNullValues() {
    throttle.recordFailure(null, null);
    assertFalse(throttle.isThrottled(null, null));
    throttle.recordSuccess(null);
  }

  /** Once the table of entries is full, the forgotten ones are purged and the others are kept. */
  @Test
  @DisplayName("Forgotten entries are purged")
  void testPurge() {
    fail(SignInThrottle.MAX_FAILURES, ADDRESS);
    clock.advance(SignInThrottle.WINDOW.plus(SignInThrottle.MAX_DELAY));
    for (int i = 0; i <= SignInThrottle.MAX_ENTRIES; i++) {
      throttle.recordFailure("user" + i + "@example.org", null);
    }
    assertTrue(throttle.size() <= SignInThrottle.MAX_ENTRIES + 1, "the forgotten entries were purged");
    assertFalse(throttle.isThrottled(EMAIL, ADDRESS));
  }

  /** A refusal longer than the window outlives it: the failures are kept, and the sign-in refused, until it ends. */
  @Test
  @DisplayName("A refusal longer than the window outlives it")
  void testRefusalOutlivesTheWindow() {
    fail(LONG_REFUSAL_FAILURES, ADDRESS);
    clock.advance(SignInThrottle.WINDOW.plus(SECOND));

    assertEquals(LONG_REFUSAL.minus(SignInThrottle.WINDOW).minus(SECOND), throttle.remainingDelay(EMAIL, null));
  }

}
