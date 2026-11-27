package controllers.auth;

import models.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import play.mvc.Http;
import repositories.AccountsRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SessionHelper}: the identifier of the signed-in account written into the session, and the
 * account and e-mail address read back from it. The {@link AccountsRepository} is a Mockito mock (a final class,
 * mocked by the inline mock maker given to the test JVM as an agent, see {@code build.sbt}): no application and no
 * database are needed.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SessionHelper")
class SessionHelperTest {

  /** The key of the session holding the identifier of the signed-in account. */
  private static final String SESSION_KEY = "iduser";

  /** The identifier of the account of the tests. */
  private static final long ACCOUNT_ID = 42L;

  /** The e-mail address of the account of the tests. */
  private static final String ACCOUNT_EMAIL = "selina.kyle@catwoman.gotham.com";

  /** The mocked {@link AccountsRepository}. */
  @Mock
  private AccountsRepository accountsRepository;

  /** The {@link SessionHelper} under test, built on the mocked repository. */
  private SessionHelper sessionHelper;

  /** Builds the {@link SessionHelper} under test on the mocked repository. */
  @BeforeEach
  void setUp() {
    sessionHelper = new SessionHelper(accountsRepository);
  }

  /**
   * Builds a request whose session holds the given value under the key of the signed-in account.
   *
   * @param value the value of the session key.
   *
   * @return the request.
   */
  private static Http.Request requestWithSession(final String value) {
    return new Http.RequestBuilder().session(SESSION_KEY, value).build();
  }

  /**
   * Builds a request without session.
   *
   * @return the request.
   */
  private static Http.Request anonymousRequest() {
    return new Http.RequestBuilder().build();
  }

  /**
   * Builds a mocked account with the identifier and the e-mail address of the tests.
   *
   * @return the account.
   */
  private static Account account() {
    final Account account = mock(Account.class);
    when(account.getEmail()).thenReturn(ACCOUNT_EMAIL);
    return account;
  }

  /** {@link SessionHelper#withAccount(Account, Http.Request)}. */
  @Nested
  @DisplayName("withAccount")
  class WithAccount {

    /** The session returned holds the identifier of the account, beside what the session already held. */
    @Test
    @DisplayName("adds the identifier of the account to the session")
    void testAddsTheIdentifier() {
      final Account account = mock(Account.class);
      when(account.getId()).thenReturn(ACCOUNT_ID);
      final Http.Request request = new Http.RequestBuilder().session("theme", "dark").build();

      final Http.Session session = sessionHelper.withAccount(account, request);

      assertEquals(Optional.of(Long.toString(ACCOUNT_ID)), session.get(SESSION_KEY));
      assertEquals(Optional.of("dark"), session.get("theme"));
      verifyNoInteractions(accountsRepository);
    }
  }

  /** {@link SessionHelper#retrieveAccount(Http.Request)}. */
  @Nested
  @DisplayName("retrieveAccount")
  class RetrieveAccount {

    /** The account of the identifier held by the session is the one found by the repository. */
    @Test
    @DisplayName("finds the account of the session")
    void testFindsTheAccount() {
      final Account account = mock(Account.class);
      when(accountsRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));

      assertEquals(Optional.of(account), sessionHelper.retrieveAccount(requestWithSession(Long.toString(ACCOUNT_ID))));
      verify(accountsRepository).findById(ACCOUNT_ID);
    }

    /** An identifier the repository does not know gives no account. */
    @Test
    @DisplayName("gives no account for an unknown identifier")
    void testUnknownAccount() {
      when(accountsRepository.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

      assertTrue(sessionHelper.retrieveAccount(requestWithSession(Long.toString(ACCOUNT_ID))).isEmpty());
    }

    /** Without session, no account is looked for. */
    @Test
    @DisplayName("gives no account without session")
    void testAnonymous() {
      assertTrue(sessionHelper.retrieveAccount(anonymousRequest()).isEmpty());
      verifyNoInteractions(accountsRepository);
    }

    /** A session value that is not a number gives no account, and no account is looked for. */
    @Test
    @DisplayName("gives no account for a malformed identifier")
    void testMalformedIdentifier() {
      assertTrue(sessionHelper.retrieveAccount(requestWithSession("not-a-number")).isEmpty());
      verifyNoInteractions(accountsRepository);
    }
  }

  /** {@link SessionHelper#retrieveEmail(Http.Request)}. */
  @Nested
  @DisplayName("retrieveEmail")
  class RetrieveEmail {

    /** The e-mail address is the one of the account of the session. */
    @Test
    @DisplayName("gives the e-mail address of the account of the session")
    void testGivesTheEmail() {
      final Account account = account();
      when(accountsRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));

      assertEquals(Optional.of(ACCOUNT_EMAIL),
                   sessionHelper.retrieveEmail(requestWithSession(Long.toString(ACCOUNT_ID))));
    }

    /** An identifier the repository does not know gives no e-mail address. */
    @Test
    @DisplayName("gives no e-mail address for an unknown identifier")
    void testUnknownAccount() {
      when(accountsRepository.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

      assertTrue(sessionHelper.retrieveEmail(requestWithSession(Long.toString(ACCOUNT_ID))).isEmpty());
    }

    /** Without session, no e-mail address is given and no account is looked for. */
    @Test
    @DisplayName("gives no e-mail address without session")
    void testAnonymous() {
      assertTrue(sessionHelper.retrieveEmail(anonymousRequest()).isEmpty());
      verifyNoInteractions(accountsRepository);
    }

    /** A session value that is not a number gives no e-mail address. */
    @Test
    @DisplayName("gives no e-mail address for a malformed identifier")
    void testMalformedIdentifier() {
      assertTrue(sessionHelper.retrieveEmail(requestWithSession("not-a-number")).isEmpty());
      verifyNoInteractions(accountsRepository);
    }
  }

}
