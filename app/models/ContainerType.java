package models;

import ch.varani.vorm.Column;
import ch.varani.vorm.Entity;
import ch.varani.vorm.Id;
import ch.varani.vorm.PrimaryKey;
import org.jooq.DSLContext;
import orm.Model;
import orm.models.ValidatableModel;
import play.data.validation.ValidationError;
import repositories.ContainerTypesRepository;

import java.util.IllegalFormatException;
import java.util.LinkedList;
import java.util.List;

/**
 * The {@code ContainerType} class is the representation of the table {@code container_type} in the
 * <em>Briventory</em> database: a model of container (for instance a given drawer cabinet), defining how many lockers
 * it can hold and how its containers are numbered. Mapped to the table {@code container_type} by vORM.
 */
@Entity(value = jooq.tables.ContainerType.class, repository = ContainerTypesRepository.class)
public final class ContainerType extends Model implements ValidatableModel<ValidationError> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier, {@code null} until the type is persisted. */
  @PrimaryKey
  @Column
  private Id<ContainerType> id;
  /** The name. */
  @Column
  private String name;
  /** The minimal amount of lockers that this type of container can hold. */
  @Column
  private short minLockers;
  /** The maximal amount of lockers that this type of container can hold. */
  @Column
  private short maxLockers;
  /** The format string that will be used to digitize the containers; {@code null} for the default of the database. */
  @Column
  private String numberFormatting;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty {@link ContainerType}, which vORM fills from the database. */
  ContainerType() {
    super();
  }

  /**
   * Creates an existing {@link ContainerType}.
   *
   * @param id the identifier.
   * @param name the name.
   * @param minLockers the minimal amount of lockers that this type of container can hold.
   * @param maxLockers the maximal amount of lockers that this type of container can hold.
   * @param numberFormatting the format string used to number the containers.
   */
  public ContainerType(final long id, final String name, final short minLockers, final short maxLockers,
                       final String numberFormatting) {
    this(name, minLockers, maxLockers, numberFormatting);
    this.id = Id.of(id);
  }

  /**
   * Creates a new {@link ContainerType}, not persisted yet.
   *
   * @param name the name.
   * @param minLockers the minimal amount of lockers that this type of container can hold.
   * @param maxLockers the maximal amount of lockers that this type of container can hold.
   * @param numberFormatting the format string used to number the containers.
   */
  ContainerType(final String name, final short minLockers, final short maxLockers, final String numberFormatting) {
    this.name = name;
    this.minLockers = minLockers;
    this.maxLockers = maxLockers;
    this.numberFormatting = numberFormatting;
  }

  // *******************************************************************************************************************
  // ValidatableModel Overrides
  // *******************************************************************************************************************

  /** The name of the attribute {@link ContainerType#numberFormatting} in the {@link ValidationError} instances. */
  private static final String FIELD_NUMBER_FORMATTING = "numberFormatting";

  /** {@inheritDoc} */
  @Override
  public List<ValidationError> validate(final DSLContext dslContext) {
    List<ValidationError> errors = new LinkedList<>();

    if (name == null || name.isBlank()) {
      errors.add(new ValidationError("name", "containerType.error.name.blank"));
    }

    if (minLockers < 1) {
      errors.add(new ValidationError("minLockers", "containerType.error.minLockers.invalid"));
    }

    if (maxLockers < minLockers) {
      errors.add(new ValidationError("maxLockers", "containerType.error.maxLockers.invalid"));
    }

    if (numberFormatting == null || numberFormatting.isBlank()) {
      errors.add(new ValidationError(FIELD_NUMBER_FORMATTING, "containerType.error.numberFormatting.blank"));
    }

    if (numberFormatting != null && !numberFormatting.isBlank() && !numberFormatting.contains("%")) {
      errors.add(new ValidationError(FIELD_NUMBER_FORMATTING, "containerType.error.numberFormatting.invalid"));
    }

    if (numberFormatting != null && !numberFormatting.isBlank()) {
      try {
        String.format(numberFormatting, 1);
      } catch (IllegalFormatException _) {
        errors.add(new ValidationError(FIELD_NUMBER_FORMATTING, "containerType.error.numberFormatting.invalid"));
      }
    }

    return errors;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier, {@code null} until the type is persisted. */
  public Id<ContainerType> getId() {
    return id;
  }

  /**
   * Sets the identifier, once the database has generated it.
   *
   * @param id the identifier.
   */
  void setId(final Id<ContainerType> id) {
    this.id = id;
  }

  /** @return the name. */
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
  public ContainerType setName(final String name) {
    this.name = name;
    return this;
  }

  /** @return the minimal amount of lockers that this type of container can hold. */
  public short getMinLockers() {
    return minLockers;
  }

  /**
   * Sets the minimal amount of lockers that this type of container can hold.
   *
   * @param minLockers the minimal amount of lockers that this type of container can hold.
   *
   * @return this instance.
   */
  public ContainerType setMinLockers(final short minLockers) {
    this.minLockers = minLockers;
    return this;
  }

  /** @return the maximal amount of lockers that this type of container can hold. */
  public short getMaxLockers() {
    return maxLockers;
  }

  /**
   * Sets the maximal amount of lockers that this type of container can hold.
   *
   * @param maxLockers the maximal amount of lockers that this type of container can hold.
   *
   * @return this instance.
   */
  public ContainerType setMaxLockers(final short maxLockers) {
    this.maxLockers = maxLockers;
    return this;
  }

  /** @return the format string that will be used to digitize the containers. */
  public String getNumberFormatting() {
    return numberFormatting;
  }

  /**
   * Sets the format string that will be used to digitize the containers.
   *
   * @param numberFormatting the format string that will be used to digitize the containers.
   *
   * @return this instance.
   */
  public ContainerType setNumberFormatting(final String numberFormatting) {
    this.numberFormatting = numberFormatting;
    return this;
  }

  /**
   * Digitize the digit given.
   *
   * @param digit the digit to use.
   *
   * @return the label, according to {@link ContainerType#getNumberFormatting()}.
   */
  public String getLabel(final int digit) {
    return String.format(numberFormatting, digit);
  }

}
