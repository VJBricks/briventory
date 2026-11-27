package database;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link BriventoryDB}: it describes the Play database {@code default} of the shared Play application
 * ({@link J5WithApplication}), a PostgreSQL database reached through JDBC.
 */
@DisplayName("BriventoryDB")
class BriventoryDBTest extends J5WithApplication {

  /** The persistence context names the Play database {@code default}. */
  @Test
  void databaseName() {
    assertEquals("default", instanceOf(BriventoryDB.class).getDatabaseName());
  }

  /** The persistence context gives the JDBC URL of a PostgreSQL database. */
  @Test
  void databaseUrl() {
    assertTrue(instanceOf(BriventoryDB.class).getDatabaseURL().startsWith("jdbc:postgresql:"), "a PostgreSQL URL");
  }

}
