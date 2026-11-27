package services.security;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code SignInThrottle} slows down the guessing of passwords ({@code SECURITY.md}, §6): it counts the failed sign-ins
 * of each account (its e-mail address) and of each client address. After {@link #MAX_FAILURES} failures within
 * {@link #WINDOW}, every sign-in of that account or from that address is refused for {@link #FIRST_DELAY}, a delay
 * doubled by each further failure, up to {@link #MAX_DELAY}. A successful sign-in forgets the failures of the account
 * (not those of the address).
 * <p>The state lives in memory, in this singleton: it is lost at a restart, which only gives an attacker a fresh
 * {@link #MAX_FAILURES}. It needs no periodic task: an entry is forgotten when it is read after its window and its
 * delay have passed, and the table is purged of such entries when it reaches {@link #MAX_ENTRIES}.</p>
 */
@Singleton
public final class SignInThrottle {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The number of failures allowed within {@link #WINDOW} before the sign-in is refused. */
  public static final int MAX_FAILURES = 5;
  /** The time after the last failure at which the failures are forgotten, unless a refusal is still running. */
  public static final Duration WINDOW = Duration.ofMinutes(15);
  /** The refusal following the {@link #MAX_FAILURES}-th failure. */
  public static final Duration FIRST_DELAY = Duration.ofMinutes(1);
  /** The longest refusal. */
  public static final Duration MAX_DELAY = Duration.ofHours(1);
  /** The number of entries from which the forgotten ones are purged. */
  public static final int MAX_ENTRIES = 10_000;

  /** The prefix of the keys of the accounts. */
  private static final String ACCOUNT_PREFIX = "account:";
  /** The prefix of the keys of the client addresses. */
  private static final String ADDRESS_PREFIX = "address:";
  /** The largest exponent of the doubling: {@code 2^6} minutes already exceed {@link #MAX_DELAY}. */
  private static final int MAX_DOUBLINGS = 6;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The clock giving the current instant. */
  private final Clock clock;
  /** The failures, by key (an account or a client address). */
  private final Map<String, Failures> failures = new ConcurrentHashMap<>();

  /**
   * The failures of one key: how many, the last one, and the end of the refusal they caused.
   *
   * @param count        the number of failures within the window.
   * @param last         the instant of the last failure.
   * @param blockedUntil the end of the refusal, or the last failure when none runs.
   */
  private record Failures(int count, Instant last, Instant blockedUntil) {

    /**
     * Tells whether these failures are forgotten at the given instant.
     *
     * @param now the current instant.
     *
     * @return {@code true} once the window after the last failure and the refusal are both over.
     */
    boolean isForgotten(final Instant now) {
      return !now.isBefore(last.plus(WINDOW)) && !now.isBefore(blockedUntil);
    }
  }

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates the throttle of the application, on the system clock. */
  @Inject
  public SignInThrottle() {
    this(Clock.systemUTC());
  }

  /**
   * Creates a throttle on the given clock.
   *
   * @param clock the clock giving the current instant.
   */
  SignInThrottle(final Clock clock) {
    this.clock = clock;
  }

  // *******************************************************************************************************************
  // Throttling
  // *******************************************************************************************************************

  /**
   * Tells whether a sign-in of an account, from a client address, must be refused without checking its credentials.
   *
   * @param email   the e-mail address given, possibly {@code null}.
   * @param address the client address, possibly {@code null}.
   *
   * @return {@code true} if a refusal of the account or of the address is running.
   */
  public boolean isThrottled(final String email, final String address) {
    return !remainingDelay(email, address).isZero();
  }

  /**
   * Returns the time left before the account and the address may try again.
   *
   * @param email   the e-mail address given, possibly {@code null}.
   * @param address the client address, possibly {@code null}.
   *
   * @return the longest of the running refusals of the account and of the address; {@link Duration#ZERO} if none.
   */
  public Duration remainingDelay(final String email, final String address) {
    final Instant now = clock.instant();
    final Duration account = remainingDelay(accountKey(email), now);
    final Duration client = remainingDelay(addressKey(address), now);
    return account.compareTo(client) >= 0 ? account : client;
  }

  /**
   * Records a failed sign-in, for the account and for the client address.
   *
   * @param email   the e-mail address given, possibly {@code null}.
   * @param address the client address, possibly {@code null}.
   */
  public void recordFailure(final String email, final String address) {
    final Instant now = clock.instant();
    if (failures.size() >= MAX_ENTRIES) {
      purge(now);
    }
    recordFailure(accountKey(email), now);
    recordFailure(addressKey(address), now);
  }

  /**
   * Records a successful sign-in: the failures of the account are forgotten.
   *
   * @param email the e-mail address of the account, possibly {@code null}.
   */
  public void recordSuccess(final String email) {
    final String key = accountKey(email);
    if (key != null) {
      failures.remove(key);
    }
  }

  /** @return the number of keys whose failures are kept, for the tests of the purge. */
  int size() {
    return failures.size();
  }

  // *******************************************************************************************************************
  // Internals
  // *******************************************************************************************************************

  /**
   * Returns the time left of the refusal of a key, forgetting its failures if they are over.
   *
   * @param key the key, possibly {@code null}.
   * @param now the current instant.
   *
   * @return the time left, or {@link Duration#ZERO}.
   */
  private Duration remainingDelay(final String key, final Instant now) {
    if (key == null) {
      return Duration.ZERO;
    }
    final Failures current = failures.computeIfPresent(key, (k, f) -> f.isForgotten(now) ? null : f);
    if (current == null || !now.isBefore(current.blockedUntil())) {
      return Duration.ZERO;
    }
    return Duration.between(now, current.blockedUntil());
  }

  /**
   * Adds a failure to a key, starting or lengthening its refusal once {@link #MAX_FAILURES} is reached.
   *
   * @param key the key, possibly {@code null} (nothing is recorded then).
   * @param now the current instant.
   */
  private void recordFailure(final String key, final Instant now) {
    if (key == null) {
      return;
    }
    failures.compute(key, (k, previous) -> {
      final int count = previous == null || previous.isForgotten(now) ? 1 : previous.count() + 1;
      return new Failures(count, now, now.plus(delayAfter(count)));
    });
  }

  /**
   * Returns the refusal caused by the given number of failures.
   *
   * @param count the number of failures within the window.
   *
   * @return {@link Duration#ZERO} below {@link #MAX_FAILURES}, then {@link #FIRST_DELAY} doubled by each further
   * failure, at most {@link #MAX_DELAY}.
   */
  private static Duration delayAfter(final int count) {
    if (count < MAX_FAILURES) {
      return Duration.ZERO;
    }
    final Duration delay = FIRST_DELAY.multipliedBy(1L << Math.min(count - MAX_FAILURES, MAX_DOUBLINGS));
    return delay.compareTo(MAX_DELAY) > 0 ? MAX_DELAY : delay;
  }

  /**
   * Removes the keys whose failures are forgotten.
   *
   * @param now the current instant.
   */
  private void purge(final Instant now) {
    failures.entrySet().removeIf(entry -> entry.getValue().isForgotten(now));
  }

  /**
   * @param email an e-mail address, possibly {@code null}.
   *
   * @return the key of the account, the address being compared without case nor surrounding spaces; {@code null} for
   * a {@code null} address.
   */
  private static String accountKey(final String email) {
    return email == null ? null : ACCOUNT_PREFIX + email.strip().toLowerCase(Locale.ROOT);
  }

  /**
   * @param address a client address, possibly {@code null}.
   *
   * @return the key of the client address, or {@code null} for a {@code null} address.
   */
  private static String addressKey(final String address) {
    return address == null ? null : ADDRESS_PREFIX + address;
  }

}
