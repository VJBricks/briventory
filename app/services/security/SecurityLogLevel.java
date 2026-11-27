package services.security;

/**
 * {@code SecurityLogLevel} is the severity of a line of the security log ({@code SECURITY.md}, §2.2). It is written in
 * the line itself, and decides the level of the SLF4J logger the line is written with.
 */
public enum SecurityLogLevel {

  /** A normal security event, kept for the audit trail: a sign-in, a sign-out, a change of credentials. */
  INFO,

  /** A refusal: wrong credentials, a locked account, a forbidden or unauthenticated access. */
  WARN,

  /** A rejected request that a legitimate browser does not send: a missing or invalid CSRF token. */
  ERROR,

  /** A breach of the integrity of the application, which needs an immediate human action. */
  CRIT

}
