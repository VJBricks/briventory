package models;

import ch.varani.vorm.Column;
import ch.varani.vorm.Entity;
import ch.varani.vorm.Id;
import ch.varani.vorm.PrimaryKey;
import orm.Model;
import repositories.LockerSizesRepository;

/**
 * A {@code LockerSize} factorises the sizes of the lockers: two (or more) lockers of the same size share it. Mapped to
 * the table {@code locker_size} by vORM.
 */
@Entity(value = jooq.tables.LockerSize.class, repository = LockerSizesRepository.class)
public final class LockerSize extends Model {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier, {@code null} until the size is persisted. */
  @PrimaryKey
  @Column
  private Id<LockerSize> id;
  /** The name. */
  @Column
  private String name;
  /** The width. */
  @Column
  private Double width;
  /** The length. */
  @Column
  private Double length;
  /** The height. */
  @Column
  private Double height;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty {@link LockerSize}, which vORM fills from the database. */
  LockerSize() {
    super();
  }

  /**
   * Creates a new {@link LockerSize}, not persisted yet.
   *
   * @param name the name.
   * @param width the width.
   * @param length the length.
   * @param height the height.
   */
  public LockerSize(final String name, final Double width, final Double length, final Double height) {
    this.name = name;
    this.width = width;
    this.length = length;
    this.height = height;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier, {@code null} until the size is persisted. */
  public Id<LockerSize> getId() {
    return id;
  }

  /**
   * Sets the identifier, as the database gives it.
   *
   * @param id the identifier.
   */
  void setId(final Id<LockerSize> id) {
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
   */
  public void setName(final String name) {
    this.name = name;
  }

  /** @return the width. */
  public Double getWidth() {
    return width;
  }

  /**
   * Sets the width.
   *
   * @param width the width.
   */
  public void setWidth(final Double width) {
    this.width = width;
  }

  /** @return the length. */
  public Double getLength() {
    return length;
  }

  /**
   * Sets the length.
   *
   * @param length the length.
   */
  public void setLength(final Double length) {
    this.length = length;
  }

  /** @return the height. */
  public Double getHeight() {
    return height;
  }

  /**
   * Sets the height.
   *
   * @param height the height.
   */
  public void setHeight(final Double height) {
    this.height = height;
  }

}
