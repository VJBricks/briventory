package repositories;

import jupiter.J5WithApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.semver.Version;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link ConfigurationRepository}: the rule deciding whether a database revision suits the application (same
 * major version), and the check against the database of the test configuration, loaded with the schema of
 * {@code conf/database} whose revision matches the {@code databaseVersion} of the build.
 */
@DisplayName("ConfigurationRepository")
class ConfigurationRepositoryTest extends J5WithApplication {

  /** The version expected by the application in the unit cases. */
  private static final Version EXPECTED = Version.parse("0.1.0");

  /** The database of the test configuration has a compatible revision: it is seen as initialized. */
  @Test
  @DisplayName("The test database is initialized")
  void testDatabaseIsInitialized() {
    assertTrue(instanceOf(ConfigurationRepository.class).isDatabaseInitialized());
  }

  /** A fresh repository reads the revision when it is asked, not when it is created, and finds it compatible. */
  @Test
  @DisplayName("A new repository reads the revision on demand")
  void testNewRepositoryReadsOnDemand() {
    final ConfigurationRepository repository = new ConfigurationRepository(instanceOf(database.BriventoryDB.class));
    assertTrue(repository.isDatabaseInitialized());
    assertTrue(repository.isDatabaseInitialized(), "a compatible revision stays compatible");
  }

  /**
   * Revisions of the same major version are compatible, whatever their minor and patch.
   *
   * @param revision a revision of major version 0.
   */
  @ParameterizedTest
  @ValueSource(strings = {"0.1.0", "0.2.0", "0.1.7"})
  @DisplayName("Same major version: compatible")
  void testSameMajorIsCompatible(final String revision) {
    assertTrue(ConfigurationRepository.isCompatible(revision, EXPECTED));
  }

  /**
   * A missing, malformed or other-major revision is not compatible, and never throws.
   *
   * @param revision the revision of the database.
   */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"1.0.0", "2.3.4", "not a version", ""})
  @DisplayName("Missing, malformed or other major version: not compatible")
  void testOtherRevisionsAreNotCompatible(final String revision) {
    assertFalse(ConfigurationRepository.isCompatible(revision, EXPECTED));
  }

}
