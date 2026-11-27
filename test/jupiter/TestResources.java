package jupiter;

/**
 * {@code TestResources} names the shared resources of the database that the tests, running concurrently
 * ({@code junit-platform.properties}), must not use at the same time, for JUnit's {@code @ResourceLock}.
 */
public final class TestResources {

  /**
   * The accounts and the administrators. The database protects the last active administrator (triggers of
   * {@code conf/database}): the tests creating, locking or deleting accounts hold this resource in read-write mode, so
   * that none of them sees the accounts of another one; the tests signing in as an administrator of the fixtures hold
   * it in read mode, so that the administrator they pick is not being deleted.
   */
  public static final String ACCOUNTS = "database.accounts";

  /** Not instantiable: a holder of constants. */
  private TestResources() {
  }

}
