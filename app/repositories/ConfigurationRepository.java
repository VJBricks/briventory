package repositories;

import database.BriventoryDB;
import jooq.tables.records.ConfigurationRecord;
import models.Configuration;
import org.jooq.exception.DataAccessException;
import org.semver.Version;
import orm.Mapper;
import orm.Repository;

import javax.inject.Inject;
import javax.inject.Singleton;

import static jooq.Tables.CONFIGURATION;

/**
 * The {@code ConfigurationRepository} handle all the database actions on the table {@link jooq.tables.Configuration}.
 * This table is a read-only one.
 */
@Singleton
public final class ConfigurationRepository extends Repository<Configuration> {

  // *******************************************************************************************************************
  // Instance factory
  // *******************************************************************************************************************
  /**
   * the {@link Mapper} that will create an instance of {@link Configuration} from an instance of
   * {@link ConfigurationRecord}.
   */
  private static final Mapper<ConfigurationRecord, Configuration> CONFIGURATION_MAPPER =
      configurationRecord -> new Configuration(configurationRecord.getDatabaseRevision());

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /**
   * The database schema version this application works with: the {@code databaseVersion} of the {@code build.sbt}
   * file, independent of the application version.
   */
  private static final Version DATABASE_VERSION = Version.parse(utils.BriventoryBuildInfo.databaseVersion());

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /**
   * {@code true} once the revision of the database has been found compatible. Until then, every check reads the
   * revision again, so that a database initialized or migrated while the application runs is seen without a restart;
   * once compatible, the revision is not read any more (a change of major version comes with a new application).
   */
  private volatile boolean compatible;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link ConfigurationRepository} using injection. Nothing is read from the database yet.
   *
   * @param briventoryDB the {@link BriventoryDB} instance.
   */
  @Inject
  public ConfigurationRepository(final BriventoryDB briventoryDB) {
    super(briventoryDB);
  }

  // *******************************************************************************************************************
  // Methods related to the database version
  // *******************************************************************************************************************

  /**
   * @return {@code true} if the database is initialized and its revision is compatible (same major version) with the
   * {@code databaseVersion} of the application, otherwise {@code false}, also when the database cannot be read.
   */
  public boolean isDatabaseInitialized() {
    if (!compatible) {
      compatible = isCompatible(readDatabaseRevision(), DATABASE_VERSION);
    }
    return compatible;
  }

  /**
   * Reads the revision of the database, from the single row of the table {@code configuration}.
   *
   * @return the revision, or {@code null} if the table is empty or cannot be read (database unreachable, schema not
   * loaded).
   */
  private String readDatabaseRevision() {
    try {
      final Configuration configuration = fetchOne(CONFIGURATION_MAPPER,
                                                   dslContext -> dslContext.selectFrom(CONFIGURATION));
      return configuration == null ? null : configuration.getDatabaseRevision();
    } catch (DataAccessException _) {
      return null;
    }
  }

  /**
   * Tells whether a database revision is compatible with the version expected by the application: same major version.
   *
   * @param revision the revision of the database, possibly {@code null} or malformed.
   * @param expected the version expected by the application.
   *
   * @return {@code true} if the revision is a semantic version of the same major version as {@code expected}.
   */
  static boolean isCompatible(final String revision, final Version expected) {
    if (revision == null) {
      return false;
    }
    try {
      return Version.parse(revision).isCompatible(expected);
    } catch (IllegalArgumentException _) {
      return false;
    }
  }

}
