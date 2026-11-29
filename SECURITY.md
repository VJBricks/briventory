# Briventory — Security Documentation

> **Purpose**: the authoritative reference for the security log of Briventory — its line contract and its DSL, the
> events the code writes, where they go and how long they are kept —, a summary of the protections configured
> around it, and the rule on the secrets the database holds (§10). It describes what exists on the branch; what is not instrumented yet is named as such. Agents load it as
> a constraint document (AGENTS.md, §12): it takes precedence over any ad-hoc security logging.
>
> **Where the mechanisms are explained**: the wiki, page *Sécurité* (`wiki/securite/securite.md`, with its diagram),
> per AGENTS.md §1.7. This document states the rules; the wiki describes the system.

---

## Table of Contents

1. [Security Event Log Format](#1-security-event-log-format)
2. [Logger, Levels and Appender](#2-logger-levels-and-appender)
3. [Authentication Events](#3-authentication-events)
4. [Authorisation and Request Integrity Events](#4-authorisation-and-request-integrity-events)
5. [Account Events](#5-account-events)
6. [Protections Around the Log](#6-protections-around-the-log)
7. [Retention](#7-retention)
8. [Implementation Checklist](#8-implementation-checklist)
9. [Threat Model Summary](#9-threat-model-summary)
10. [Secrets at Rest](#10-secrets-at-rest)

---

## 1. Security Event Log Format

Every security-relevant line conforms to a single format. It is a **data contract**: `services.security.SecurityLogLine`
holds it in one place, and its `format()` and `parse()` are asserted inverse of each other for every event code and
every level by `SecurityLogLineTest`. A change of the format that the parser does not follow fails the build.

### 1.1 Canonical Format

```
BRIVENTORY_SECURITY | LEVEL | SRC_IP | EVENT | key1=value1 key2=value2 …
```

| Field | Description | Example |
|---|---|---|
| `LEVEL` | Severity, `SecurityLogLevel`: `INFO`, `WARN`, `ERROR`, `CRIT` (§2.2) | `WARN` |
| `SRC_IP` | Client address, from `request.remoteAddress()` | `192.0.2.10` |
| `EVENT` | Event code, `SecurityEventCode` (§1.4) | `AUTH_SIGNIN_FAIL` |
| attributes | Zero or more `key=value` tokens, one space apart, in the order of `SecurityLogKey` | `identity=account:42 reason=wrong_password` |

Rules of the attributes:

- **Closed set of keys**, `services.security.SecurityLogKey`: `identity`, `method`, `path`, `service`, `reason`. No
  other key can be written: this is how the log stays free of personal data. Adding a key is a decision about the
  data the log keeps, not a mere code change.
- **No free text, no personal data.** A value holds neither space nor pipe (the DSL replaces them with `_`). Never an
  e-mail address, a password, a token, a name or a message of a framework.
- **`identity`** is `account:<id>` for a known account, otherwise the client address. **`path`** is the path of the
  request, without its query string.
- **A reader ignores what it does not know**: an unknown key is skipped; a line with an unknown level or code is no
  security line for it — never a failure. The prefix `BRIVENTORY_SECURITY | ` anchors the line whatever logback writes
  before it.

### 1.2 The DSL — the only way to write a line

Security lines are written **exclusively** through `services.security.SecurityLogger`, an injected singleton:

```java
securityLogger.event()
              .code(SecurityEventCode.AUTH_SIGNIN_FAIL)
              .level(SecurityLogLevel.WARN)
              .request(request)                       // source, identity (client address), method, path
              .account(account)                       // identity = account:<id>
              .attribute(SecurityLogKey.REASON, "wrong_password")
              .emit();
```

`code`, `level` and `source` (given by `request(…)` or `source(…)`) are mandatory: `emit()` throws
`IllegalStateException` without them. Writing the prefix by hand anywhere else is refused by Checkstyle (rule
`RAW_SECURITY_LOG` of `checkstyle.xml`, the package `services.security` alone being exempt in
`checkstyle-suppressions.xml`).

### 1.3 Event Taxonomy

| Code | Level | Written by | Attributes |
|---|---|---|---|
| `AUTH_SIGNIN_SUCCESS` | INFO | `PublicAuthController.doSignIn` | identity (account), method, path |
| `AUTH_SIGNIN_FAIL` | WARN | `PublicAuthController.doSignIn` | identity (client or account), reason `unknown_account` or `wrong_password` |
| `AUTH_SIGNIN_LOCKED` | WARN | `PublicAuthController.doSignIn` | identity (account) |
| `AUTH_SIGNIN_THROTTLED` | WARN | `PublicAuthController.doSignIn` | identity (client) |
| `AUTH_SIGNOUT` | INFO | `SecuredAuth.signOut` | identity (account) |
| `AUTH_UNAUTHENTICATED` | INFO | `SignedInAuthenticator.onUnauthorized` | identity (client), path |
| `AUTH_SESSION_REVOKED` | WARN | `SignedInAuthenticator.onUnauthorized` | identity (account or client), path, reason `locked` or `unknown_account` |
| `AUTH_ADMIN_SIGNUP` | INFO | `PublicAuthController.doAdminSignUp` | identity (the new administrator) |
| `AUTH_ADMIN_SIGNUP_DENIED` | WARN | `PublicAuthController.doAdminSignUp` | identity (client) |
| `AUTHZ_FORBIDDEN` | WARN | `ErrorsController.forbidden` | identity (client), path |
| `CSRF_REJECTED` | ERROR | `globalhandlers.CsrfErrorHandler` | identity (client), method, path |
| `ACCOUNT_PASSWORD_CHANGED` | INFO | `AccountsController.updateCredentials` | identity (account) |
| `ACCOUNT_PASSWORD_CHANGE_FAIL` | WARN | `AccountsController.updateCredentials` | identity (account), reason `invalid_form` |
| `ACCOUNT_EMAIL_CHANGED` | INFO | `AccountsController.updateEmail` | identity (account) — never the address |
| `ACCOUNT_TOKENS_UPDATED` | INFO | `AccountsController.update*Tokens` | identity (account), service |
| `ACCOUNT_TOKENS_DELETED` | INFO | `AccountsController.delete*Tokens` | identity (account), service |

Every line also carries `method` and `path` when it is written from a request.

---

## 2. Logger, Levels and Appender

### 2.1 Dedicated Logger

The lines are written on the SLF4J logger named **`security`** (`SecurityLogger.LOGGER_NAME`), never on the logger of
a class: no other code writes there, and its lines go to no other appender (`additivity="false"`).

### 2.2 Level Rules

| Level | Use | SLF4J level |
|---|---|---|
| `INFO` | A normal security event, kept for the audit trail (sign-in, sign-out, changes of credentials and tokens) | `info` |
| `WARN` | A refusal: wrong credentials, a locked account, an unauthenticated or forbidden access | `warn` |
| `ERROR` | A request a legitimate browser does not send (a missing or invalid CSRF token) | `error` |
| `CRIT` | A breach of the integrity of the application needing an immediate human action (none is written today) | `error` |

### 2.3 Dedicated Appender

`conf/logback.xml` routes the logger `security`, at the level `INFO`, to the appender `SECURITY` (behind an
`AsyncAppender` that never discards a line): the file `logs/security.log` under the home of the application, one line
per event, prefixed by the ISO-8601 date in UTC.

---

## 3. Authentication Events

- A sign-in is refused with **one message** whatever the cause (unknown address, wrong password, locked account), so
  that the page reveals nothing; the log tells the causes apart (§1.3).
- A **locked account** cannot sign in, even with the right password (`AUTH_SIGNIN_LOCKED`).
- After a sign-in, the application only redirects to **one of its own paths**: an absolute or protocol-relative URL
  given with the form is replaced by the index page (no open redirect, `PublicAuthController.isLocalPath`).
- The **administrator sign-up** creates the first administrator only: once an active administrator exists, the page
  and its submission answer `403` (`AUTH_ADMIN_SIGNUP_DENIED`, `AUTHZ_FORBIDDEN`).
- **Repeated failures** are throttled (`services.security.SignInThrottle`): the failed sign-ins of each account (its
  e-mail address, without case) and of each client address are counted; after **5 failures within 15 minutes**, every
  sign-in of that account or from that address is refused for **1 minute**, a delay doubled by each further failure up
  to **1 hour**. The refusal comes before the password is checked, answers `429` with its own message, and is written
  (`AUTH_SIGNIN_THROTTLED`). A successful sign-in forgets the failures of the account, not those of the address. The
  counters live in memory (lost at a restart) and are forgotten once their window and delay are over; the table is
  purged of them when it reaches 10 000 entries, so no periodic task is needed.
- The **session is checked at every secured request** (`SignedInAuthenticator`): an account locked or deleted since
  it signed in loses its session, which is emptied, and the revocation is written (`AUTH_SESSION_REVOKED`).
- The **sign-out** is a `POST` carrying its CSRF token (a button of the sidebar): another site cannot sign an account
  out with a link or an image.

Not instrumented yet: the expiry of a session. OpenID Connect will replace the passwords (AGENTS.md, §12.2) and its
events will join this taxonomy.

## 4. Authorisation and Request Integrity Events

- Every answer through the forbidden page is written (`AUTHZ_FORBIDDEN`).
- Every request rejected by the CSRF filter is written at the level `ERROR` (`CSRF_REJECTED`), then answered `403` by
  the error handler of the application. The message of the filter is free text and is not written.

## 5. Account Events

The changes an account makes to its password, its e-mail address and the tokens of its external services are written
at the level `INFO`, with the service concerned, never with the value: neither the address, nor the password, nor a
token reaches the log.

---

## 6. Protections Around the Log

Configured in `conf/application.conf` and described in AGENTS.md §12:

- **Content Security Policy** (`CSPFilter`): the policy of AGENTS.md §12.3, with a nonce on every script and
  stylesheet; no inline script, style or event handler.
- **CSRF** (`CSRFFilter`): every state-changing request carries the token, as the form field `csrfToken` or the header
  `Csrf-Token` (the TypeScript modules, through `fetchWithCsrf`, which refuses a URL outside the origin of the page, so
  the token never leaves it). No route is exempt (`+noCSRF`).
- **Security headers** (`SecurityHeadersFilter`): `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`,
  `Referrer-Policy: strict-origin-when-cross-origin`.
- **Allowed hosts** (`AllowedHostsFilter`): `localhost`, `127.0.0.1` and `BRIVENTORY_HOST`.
- **Passwords**: bcrypt, strength checked by `nbvcxz`.

## 7. Retention

The security log is **rolled every day** and **kept 365 days**, compressed (`logs/security.<date>.log.gz`), and never
grows beyond **1 GB** in all: the oldest files go first (`TimeBasedRollingPolicy` of `conf/logback.xml`). One year
covers the audit of an incident discovered late, while the lines hold no personal data beyond the client address and
the id of an account. A deployment that ships the logs elsewhere applies the same retention there.

## 8. Implementation Checklist

When a security-relevant entry point is added or changed:

- [ ] Its outcome is written through `SecurityLogger` (§1.2), with an existing code or a new one added to
      `SecurityEventCode` **and** to the table of §1.3.
- [ ] Only the keys of `SecurityLogKey` are used; no personal data, no secret, no free text.
- [ ] The level follows §2.2.
- [ ] A test asserts the line (`controllers.auth.SecurityEventsTest` and `services.security.SecurityLogRecorder` show
      how), and `SecurityLogLineTest` still passes for every code.
- [ ] `sbt checkstyle` reports no `RAW_SECURITY_LOG`.
- [ ] The wiki page *Sécurité* follows.

## 9. Threat Model Summary

| Threat | Mitigation |
|---|---|
| Credential guessing | Common refusal message; failures written (`AUTH_SIGNIN_FAIL`); throttling per account and per client address (`AUTH_SIGNIN_THROTTLED`) |
| Use of a locked or deleted account | Sign-in refused (`AUTH_SIGNIN_LOCKED`); open sessions revoked at their next request (`AUTH_SESSION_REVOKED`) |
| Forced sign-out from another site | Sign-out by `POST` with its CSRF token only |
| Takeover through the administrator sign-up | Closed once an active administrator exists |
| Open redirect after the sign-in | Only local paths are followed |
| Cross-site request forgery | CSRF filter on every state-changing request, rejections written |
| Cross-site scripting | Twirl escaping, CSP with nonces, no inline script or handler |
| Clickjacking | `frame-ancestors 'none'`, `X-Frame-Options: DENY` |
| Host header injection | Allowed hosts filter |
| Leak of personal data through the log | Closed set of keys, no free text, identity by account id |
| Tampering with the log | Dedicated file outside the web root; no integrity protection of the file itself |

## 10. Secrets at Rest

Every password or access key that a table holds is **encrypted with the key of the application**, never stored in
clear: the tokens of the external services (BrickLink, BrickSet, Rebrickable), their passwords and API keys, and any
credential added later.

- The key comes from the environment or a configuration file outside the repository (AGENTS.md §12.1), never from the
  code or the database; a database read without it gives no usable secret.
- The encryption is authenticated (an AEAD cipher, a fresh nonce for every value), so that a value altered in the
  database is refused instead of being decrypted to garbage.
- The column holds the ciphertext with its nonce: its domain is sized for it, not for the clear value.
- The password of an **account** is the one exception: the application never needs to read it back, so it is
  **hashed** with bcrypt (§6), one way, which a stolen key cannot reverse.
- A decrypted secret lives in memory only for the call that needs it; it never reaches the log (§1), a template or
  an API response.

**State**: the tokens of the external services are still stored in clear (`bricklink_tokens`, `brickset_tokens`,
`rebrickable_tokens`). Encrypting them changes the schema (the domain `domain_token` is too short for a ciphertext) and
is proposed to a maintainer first (AGENTS.md §7.4).
