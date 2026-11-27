package services.security;

/**
 * {@code SecurityLogKey} is the closed set of the keys an attribute of the security log may have ({@code SECURITY.md},
 * §1.1). Only these can be written: this is how the log stays free of personal data (no e-mail address, no password, no
 * token, no free text). The attributes of a line are written in the order of this enumeration.
 */
public enum SecurityLogKey {

  /** Who acted: {@code account:<id>} for a known account, otherwise the client address. */
  IDENTITY("identity"),

  /** The HTTP method of the request. */
  METHOD("method"),

  /** The path of the request, without its query string. */
  PATH("path"),

  /** The external service whose tokens changed: {@code bricklink}, {@code brickset} or {@code rebrickable}. */
  SERVICE("service"),

  /** The reason of a refusal, as a code from {@link SecurityEventCode}'s documentation (never free text). */
  REASON("reason");

  /** The key, as written in the line. */
  private final String key;

  /**
   * Creates a new {@link SecurityLogKey}.
   *
   * @param key the key, as written in the line.
   */
  SecurityLogKey(final String key) {
    this.key = key;
  }

  /**
   * Returns the key as written in the line.
   *
   * @return the key.
   */
  public String key() {
    return key;
  }

  /**
   * Finds the {@link SecurityLogKey} written as {@code key}.
   *
   * @param key the key, as written in a line.
   *
   * @return the {@link SecurityLogKey}, or {@code null} if the key is unknown (a reader ignores it).
   */
  static SecurityLogKey fromKey(final String key) {
    for (final SecurityLogKey candidate : values()) {
      if (candidate.key.equals(key)) {
        return candidate;
      }
    }
    return null;
  }

}
