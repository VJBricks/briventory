package models;

import jooq.tables.records.LockerRecord;
import org.jooq.DSLContext;
import orm.Model;
import orm.ModelLoader;
import orm.RepositoriesHandler;
import orm.models.DeletableModel;
import orm.models.PersistableModel1;
import orm.models.ValidatableModel;
import play.data.validation.ValidationError;
import repositories.LockerSizesRepository;

import java.util.Objects;

import static jooq.Tables.LOCKER;

/**
 * The {@code Locker} class is the representation of the table {@code locker} in the <em>Briventory</em> database: a
 * single compartment of a {@link Container} (a drawer, a box...), of a given {@link LockerSize}.
 */
public final class Locker extends Model implements
    PersistableModel1<Locker, LockerRecord>,
    ValidatableModel<ValidationError>,
    DeletableModel<Locker, ValidationError, LockerRecord> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier of this {@link Locker}. */
  private Long id;

  /** The {@link ModelLoader} that will handle the instance of {@link LockerSize}. */
  private final ModelLoader<Long, LockerSize> lockerSizeLoader =
      RepositoriesHandler.of(LockerSizesRepository.class)
                         .createModelLoader();

  /** The position of the locker in its container. */
  private Short position;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty instance of {@link Locker}. */
  public Locker() { /* No-Op */ }

  /**
   * Creates an instance of {@link Locker}.
   *
   * @param id the identifier.
   * @param idLockerSize the identifier of the {@link LockerSize}.
   * @param position the position of the locker in its container.
   */
  public Locker(final long id, final long idLockerSize, final short position) {
    this.id = id;
    lockerSizeLoader.setKey(idLockerSize);
    this.position = position;
  }

  // *******************************************************************************************************************
  // PersistableModel1 Overrides
  // *******************************************************************************************************************

  @Override
  public LockerRecord createRecord1(final DSLContext dslContext) {
    final LockerRecord lockerRecord = dslContext.newRecord(LOCKER);
    lockerRecord.setIdLockerSize(lockerSizeLoader.getKey());
    // A new locker leaves its identifier to the database (bigserial): an explicit NULL would be inserted as is.
    if (id != null) {
      lockerRecord.setId(id);
    }
    return lockerRecord;
  }

  @Override
  public void refresh1(final LockerRecord lockerRecord) {
    id = lockerRecord.getId();
  }

  // *******************************************************************************************************************
  // DeletableModel Overrides
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public LockerRecord createDeletionRecord(final DSLContext dslContext) {
    return createRecord1(dslContext);
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  // *******************************************************************************************************************
  // Object Overrides
  // *******************************************************************************************************************

  /**
   * Two lockers are equal when they have the same identifier, size and position: the lockers loader of a container
   * compares the lockers it holds with those of the database to know whether they changed.
   *
   * @param o the object to compare with.
   *
   * @return {@code true} if {@code o} is a {@link Locker} with the same identifier, size and position.
   */
  @Override
  public boolean equals(final Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Locker other)) {
      return false;
    }
    return Objects.equals(id, other.id)
           && Objects.equals(getIdLockerSize(), other.getIdLockerSize())
           && Objects.equals(position, other.position);
  }

  /** @return the hash code of the identifier, size and position, consistent with {@link #equals(Object)}. */
  @Override
  public int hashCode() {
    return Objects.hash(id, getIdLockerSize(), position);
  }

  /** @return the identifier, {@code null} until this locker is persisted. */
  public Long getId() {
    return id;
  }

  /** @return the identifier of the {@link LockerSize} of this locker. */
  public Long getIdLockerSize() {
    return lockerSizeLoader.getKey();
  }

  /** @return the position of this locker in its container. */
  public Short getPosition() {
    return position;
  }

  /**
   * Sets the identifier of the {@link LockerSize} of this locker.
   *
   * @param idLockerSize the identifier of the {@link LockerSize}.
   */
  public void setIdLockerSize(final Long idLockerSize) {
    lockerSizeLoader.setKey(idLockerSize);
  }

  /**
   * Sets the position of this locker in its container.
   *
   * @param position the position of the locker in its container.
   */
  public void setPosition(final Short position) {
    this.position = position;
  }

}
