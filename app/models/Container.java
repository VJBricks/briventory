package models;

import ch.varani.vorm.Id;
import jooq.tables.records.ContainerRecord;
import org.jooq.DSLContext;
import orm.Action;
import orm.ManyModelsLoader;
import orm.Model;
import orm.ModelActions;
import orm.ModelLoader;
import orm.RepositoriesHandler;
import orm.models.DeletableModel;
import orm.models.ValidatableModel;
import play.data.validation.ValidationError;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;
import repositories.LockersRepository;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

import static jooq.Tables.CONTAINER;

/**
 * The {@code Container} class is the representation of the table {@code container} in the <em>Briventory</em>
 * database: a physical piece of storage (a drawer cabinet, a box...) of a given {@link ContainerType}, holding
 * {@link Locker} instances.
 * <p>A container is either a {@link PrivateContainer}, owned by an {@link Account}, or a {@link SharedContainer}; each
 * subclass persists its own additional record.</p>
 */
public abstract class Container
    extends Model
    implements ValidatableModel<ValidationError>,
    DeletableModel<Container, ValidationError, ContainerRecord> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier. */
  private Long id;
  /** The {@link ModelLoader} instance to retrieve the corresponding {@link ContainerType}. */
  private final ModelLoader<Long, ContainerType> containerTypeLoader =
      RepositoriesHandler.of(ContainerTypesRepository.class)
                         .createModelLoader();
  /** The {@link ManyModelsLoader} instance to retrieve the associated {@link Locker} instances. */
  @SuppressWarnings("this-escape")
  private final ManyModelsLoader<Container, Locker> lockersLoader =
      RepositoriesHandler.of(LockersRepository.class)
                         .createLockersLoader(this);

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link Container}.
   *
   * @param id the identifier of this {@link Container}.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   * @param lockers the {@link List} of {@link Locker} instances. If set to {@code null}, the {@link List} has not been
   * fetched yet.
   */
  @SuppressWarnings("this-escape")
  protected Container(final long id, final long idContainerType, final List<Locker> lockers) {
    this.id = id;
    containerTypeLoader.setKey(idContainerType);
    lockersLoader.setKey(this);
    if (lockers != null) {
      lockersLoader.setValue(lockers);
    }
  }

  /**
   * Creates a new instance of {@link Container}.
   *
   * @param containerType the {@link ContainerType}.
   */
  @SuppressWarnings("this-escape")
  protected Container(final ContainerType containerType) {
    containerTypeLoader.setKey(Id.valueOf(containerType.getId()));
    containerTypeLoader.setValue(containerType);
    lockersLoader.setKey(this);
  }

  /**
   * Creates a new instance of {@link Container}.
   *
   * @param id id the identifier.
   * @param containerType the {@link ContainerType}.
   */
  protected Container(final long id, final ContainerType containerType) {
    this(containerType);
    this.id = id;
  }

  // *******************************************************************************************************************
  // PersistableModel1 Overrides
  // *******************************************************************************************************************

  /**
   * Creates the {@link ContainerRecord} matching this container, for the {@code PersistableModel2} implementations of
   * the subclasses. The identifier is only set when this container has already been persisted.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the {@link ContainerRecord}.
   */
  public final ContainerRecord createRecord1(final DSLContext dslContext) {
    final ContainerRecord containerRecord = dslContext.newRecord(CONTAINER);
    containerRecord.setIdContainerType(containerTypeLoader.getKey());
    if (id != null) {
      containerRecord.setId(id);
    }
    return containerRecord;
  }

  /**
   * Refreshes this container with the {@link ContainerRecord} that has been persisted, to retrieve the generated
   * identifier.
   *
   * @param containerRecord the persisted {@link ContainerRecord}.
   */
  public final void refresh1(final ContainerRecord containerRecord) {
    id = containerRecord.getId();
  }

  @Override
  public final ContainerRecord createDeletionRecord(final DSLContext dslContext) {
    return createRecord1(dslContext);
  }

  /**
   * Persists the lockers of this container, once the container records are written: the lockers removed from the
   * container are deleted, the others are persisted with their position ({@code container_composition}). Nothing is
   * done when the lockers have not been loaded or set.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   *
   * @return the {@link Action} instances persisting the lockers.
   */
  public List<Action> getPostPersistenceActions(final DSLContext dslContext) {
    return ModelActions.fromLazyLoader(dslContext, lockersLoader);
  }

  /**
   * Deletes the lockers of this container, and their position, before the container itself: the foreign keys of
   * {@code container_composition} would refuse the deletion otherwise.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   *
   * @return the {@link Action} instances deleting the lockers of this container.
   */
  @Override
  public List<Action> getPreDeletionActions(final DSLContext dslContext) {
    return RepositoriesHandler.of(LockersRepository.class).createDeletionActions(dslContext, this);
  }

  // *******************************************************************************************************************
  // ValidatableModel Overrides
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public List<ValidationError> validate(final DSLContext dslContext) {
    List<ValidationError> errors = new LinkedList<>();
    if (containerTypeLoader.getKey() == null) {
      errors.add(new ValidationError("idContainerType", "container.error.containerType.missing"));
    }
    return errors;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier. */
  public Long getId() {
    return id;
  }

  /** @return the identifier of the {@link ContainerType}. */
  public Long getIdContainerType() {
    return containerTypeLoader.getKey();
  }

  /** @return the {@link ContainerType} instance, or {@code null}. */
  public ContainerType getContainerType() {
    return containerTypeLoader.getValue();
  }

  /**
   * Sets the identifier of the {@link ContainerType}.
   *
   * @param <C> the real subtype of {@link Container}.
   * @param idContainerType the identifier of the {@link ContainerType}.
   *
   * @return this instance.
   */
  @SuppressWarnings("unchecked")
  public final <C extends Container> C setIdContainerType(final Long idContainerType) {
    containerTypeLoader.setKey(idContainerType);
    return (C) this;
  }

  /**
   * Sets the {@link ContainerType}.
   *
   * @param <C> the real subtype of {@link Container}.
   * @param containerType the {@link ContainerType}.
   *
   * @return this instance.
   */
  @SuppressWarnings("unchecked")
  public final <C extends Container> C setContainerType(final ContainerType containerType) {
    containerTypeLoader.setKey(Id.valueOf(containerType.getId()));
    containerTypeLoader.setValue(containerType);
    return (C) this;
  }

  /**
   * Sets the {@link Locker} instances of this container, replacing the ones already loaded.
   *
   * @param <C> the real subtype of {@link Container}.
   * @param lockers the {@link List} of {@link Locker} instances; {@code null} is replaced by an empty list.
   *
   * @return this instance.
   */
  @SuppressWarnings("unchecked")
  public final <C extends Container> C setLockers(final List<Locker> lockers) {
    lockersLoader.setValue(lockers == null ? new LinkedList<>() : lockers);
    return (C) this;
  }

  /**
   * Returns the {@link Locker} instances of this container, fetching them from the database on the first call.
   *
   * @return an unmodifiable {@link List} of {@link Locker} instances, empty if there is none or for a container not
   * persisted yet (its loader always has a key, the container itself, and never gives {@code null}).
   */
  public final List<Locker> getLockers() {
    return Collections.unmodifiableList(lockersLoader.getValue());
  }

  /** @return every {@link Container} of the database, private and shared ones. */
  public static List<Container> getAll() {
    return RepositoriesHandler.of(ContainersRepository.class).getAll();
  }

}
