package jupiter;

import org.junit.jupiter.api.function.Executable;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * {@code CommitRefusals} asserts that the database refuses a transaction, for the tests of the constraints it checks:
 * the deferred constraint triggers and the deferred unique constraints raise their error at the commit, which Play
 * rethrows as the {@link SQLException} of the driver, undeclared; an immediate constraint raises it through jOOQ,
 * wrapped. Either way, the assertion looks for the {@link SQLException} among the causes of what was thrown.
 */
public final class CommitRefusals {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The SQLSTATE of a {@code check_violation}, raised by the constraint triggers. */
  public static final String CHECK_VIOLATION = "23514";
  /** The SQLSTATE of a {@code unique_violation}. */
  public static final String UNIQUE_VIOLATION = "23505";

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Not instantiable: a holder of assertions. */
  private CommitRefusals() {
  }

  // *******************************************************************************************************************
  // Assertions
  // *******************************************************************************************************************

  /**
   * Asserts that a transaction is refused by the database with the given error, raised by the given constraint.
   *
   * @param sqlState the expected SQLSTATE, e.g. {@link #CHECK_VIOLATION}.
   * @param constraint the name of the trigger or of the constraint expected in the message of the error.
   * @param transaction runs the transaction, through the persistence layer.
   */
  public static void assertRefused(final String sqlState, final String constraint, final Executable transaction) {
    final Throwable thrown = assertThrows(Exception.class, transaction);
    for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
      if (cause instanceof final SQLException sqlException) {
        assertEquals(sqlState, sqlException.getSQLState(), "the SQLSTATE of the error");
        assertTrue(sqlException.getMessage().contains(constraint), "raised by " + constraint);
        return;
      }
    }
    fail("no SQLException in the causes of " + thrown);
  }

}
