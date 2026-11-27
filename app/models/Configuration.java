package models;

import orm.Model;

/**
 * The {@code Configuration} class is the representation of the table {@code configuration} in the <em>Briventory</em>
 * database. It holds the revision of the database schema, used to detect the migrations to apply.
 */
public final class Configuration extends Model {
  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The revision of the database. */
  private final String databaseRevision;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new {@link Configuration} instance.
   *
   * @param databaseRevision the {@link String} representing the semantic versioning of the database.
   */
  public Configuration(final String databaseRevision) {
    this.databaseRevision = databaseRevision;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the {@link String} representing the semantic versioning of the database. */
  public String getDatabaseRevision() {
    return databaseRevision;
  }

}
