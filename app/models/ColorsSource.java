package models;

import ch.varani.vorm.Column;
import ch.varani.vorm.Entity;
import ch.varani.vorm.Id;
import ch.varani.vorm.PrimaryKey;
import org.jooq.DSLContext;
import orm.Model;
import orm.models.ValidatableModel;
import play.data.validation.ValidationError;
import repositories.ColorsSourcesRepository;

import java.util.LinkedList;
import java.util.List;

/**
 * The {@code ColorsSource} class is a known source of colors (a name and a URL), one of which an {@link Account} can
 * use as its default. Mapped to the table {@code color_source} by vORM.
 */
@Entity(value = jooq.tables.ColorSource.class, repository = ColorsSourcesRepository.class)
public final class ColorsSource extends Model implements ValidatableModel<ValidationError> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier of this {@link ColorsSource}. */
  @PrimaryKey
  @Column
  private Id<ColorsSource> id;
  /** The name. */
  @Column
  private String name;
  /** The URL of this {@link ColorsSource}. */
  @Column
  private String url;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty {@link ColorsSource}, which vORM fills from the database. */
  ColorsSource() {
    super();
  }

  /**
   * Creates an instance of {@link ColorsSource}.
   *
   * @param id the identifier.
   * @param name the name.
   * @param url the URL of the source.
   */
  public ColorsSource(final long id, final String name, final String url) {
    this.id = Id.of(id);
    this.name = name;
    this.url = url;
  }

  // *******************************************************************************************************************
  // ValidatableModel Overrides
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public List<ValidationError> validate(final DSLContext dslContext) {
    List<ValidationError> errors = new LinkedList<>();
    if (name == null || name.isBlank()) {
      errors.add(new ValidationError("name", "colorsSource.error.name.empty"));
    }
    if (url == null || url.isBlank()) {
      errors.add(new ValidationError("url", "colorsSource.error.url.empty"));
    }
    return errors;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier of this {@link ColorsSource}. */
  public Id<ColorsSource> getId() {
    return id;
  }

  /**
   * Sets the identifier.
   *
   * @param id the identifier.
   *
   * @return this instance.
   */
  ColorsSource setId(final Id<ColorsSource> id) {
    this.id = id;
    return this;
  }

  /** @return the name of the source. */
  public String getName() {
    return name;
  }

  /**
   * Sets the name.
   *
   * @param name the name.
   *
   * @return this instance.
   */
  public ColorsSource setName(final String name) {
    this.name = name;
    return this;
  }

  /** @return the URL for the source. */
  public String getUrl() {
    return url;
  }

  /**
   * Sets the URL.
   *
   * @param url the URL.
   *
   * @return this instance.
   */
  public ColorsSource setUrl(final String url) {
    this.url = url;
    return this;
  }

}
