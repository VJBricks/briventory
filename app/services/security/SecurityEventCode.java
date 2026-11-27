package services.security;

/**
 * {@code SecurityEventCode} is the taxonomy of the security events of Briventory ({@code SECURITY.md}, §1.4). A code
 * names what happened; the attributes of the line ({@link SecurityLogKey}) tell to whom and where.
 */
public enum SecurityEventCode {

  // *******************************************************************************************************************
  // Authentication
  // *******************************************************************************************************************

  /** An account signed in. */
  AUTH_SIGNIN_SUCCESS,

  /**
   * A sign-in was refused because of its credentials; {@code reason} is {@code unknown_account} or
   * {@code wrong_password}.
   */
  AUTH_SIGNIN_FAIL,

  /** A sign-in with valid credentials was refused because the account is locked. */
  AUTH_SIGNIN_LOCKED,

  /**
   * A sign-in was refused before its credentials were checked, too many sign-ins of its account or from its client
   * address having failed ({@code services.security.SignInThrottle}).
   */
  AUTH_SIGNIN_THROTTLED,

  /** An account signed out. */
  AUTH_SIGNOUT,

  /** A request reached a secured action without a signed-in session, and was redirected to the sign-in page. */
  AUTH_UNAUTHENTICATED,

  /**
   * A signed-in session was revoked at a secured request, its account having been locked or deleted since it signed
   * in; {@code reason} is {@code locked} or {@code unknown_account}.
   */
  AUTH_SESSION_REVOKED,

  /** The first administrator was created by the administrator sign-up. */
  AUTH_ADMIN_SIGNUP,

  /** The administrator sign-up was refused, an active administrator existing already. */
  AUTH_ADMIN_SIGNUP_DENIED,

  // *******************************************************************************************************************
  // Authorisation and request integrity
  // *******************************************************************************************************************

  /** A request was answered with the forbidden page. */
  AUTHZ_FORBIDDEN,

  /** A state-changing request was rejected by the CSRF filter (missing or invalid token). */
  CSRF_REJECTED,

  // *******************************************************************************************************************
  // Account
  // *******************************************************************************************************************

  /** An account changed its password. */
  ACCOUNT_PASSWORD_CHANGED,

  /**
   * A change of password was refused by the validation of its form (for instance, a wrong current password);
   * {@code reason} is {@code invalid_form}.
   */
  ACCOUNT_PASSWORD_CHANGE_FAIL,

  /** An account changed its e-mail address (the address itself is never logged). */
  ACCOUNT_EMAIL_CHANGED,

  /** An account set or replaced the tokens of an external service ({@code service}). */
  ACCOUNT_TOKENS_UPDATED,

  /** An account deleted the tokens of an external service ({@code service}). */
  ACCOUNT_TOKENS_DELETED

}
