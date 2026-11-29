package models;

import ch.varani.vorm.Column;
import ch.varani.vorm.Entity;
import ch.varani.vorm.Id;
import ch.varani.vorm.OptionalRef;
import ch.varani.vorm.PersistenceListener;
import ch.varani.vorm.PrimaryKey;
import ch.varani.vorm.Ref;
import jooq.tables.Container.Columns;
import org.jooq.DSLContext;
import orm.Action;
import orm.ManyModelsLoader;
import orm.Model;
import orm.ModelActions;
import orm.RepositoriesHandler;
import orm.models.ValidatableModel;
import play.data.validation.ValidationError;
import repositories.ContainersRepository;
import repositories.LockersRepository;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * The {@code Container} class is the representation of the table {@code container} in the <em>Briventory</em>
 * database: a physical piece of storage (a drawer cabinet, a box...) of a given {@link ContainerType}, holding
 * {@link Locker} instances.
 * <p>An entity of vORM, the abstract parent of the partition {@code kind} of its table: a container is either a
 * {@link PrivateContainer}, owned by an {@link Account}, or a {@link SharedContainer}. Its lockers are still models of
 * the former ORM (a composition, mapped by vORM later): they are persisted after the container and deleted before it,
 * in the same transaction, as a {@link PersistenceListener}.</p>
 */
@Entity(value = jooq.tables.Container.class, repository = ContainersRepository.class)
public abstract sealed class Container
    extends Model
    implements ValidatableModel<ValidationError>, PersistenceListener
    permits PrivateContainer, SharedContainer {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier, {@code null} until the container is persisted. */
  @PrimaryKey
  @Column
  private Id<Container> id;
  /**
   * The {@link ContainerType} of the container, empty until it is given. The column is nullable in the schema, the
   * type being required by {@link #validate(DSLContext)} only.
   */
  @Column(Columns.ID_CONTAINER_TYPE)
  private OptionalRef<ContainerType> type = OptionalRef.empty();
  /** The {@link ManyModelsLoader} instance to retrieve the associated {@link Locker} instances. */
  @SuppressWarnings("this-escape")
  private final ManyModelsLoader<Container, Locker> lockersLoader =
      RepositoriesHandler.of(LockersRepository.class)
                         .createLockersLoader(this);

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty container, which the metamodel of vORM fills from the database. */
  Container() {
    super();
  }

  /**
   * Creates a new instance of {@link Container}.
   *
   * @param id the identifier of this {@link Container}.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   * @param lockers the {@link List} of {@link Locker} instances. If set to {@code null}, the {@link List} has not been
   * fetched yet.
   */
  protected Container(final long id, final long idContainerType, final List<Locker> lockers) {
    this.id = Id.of(id);
    this.type = OptionalRef.of(Ref.of(Id.of(idContainerType)));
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
    setContainerType(containerType);
  }

  /**
   * Creates the container that replaces another one of the other kind, keeping its identifier and its type.
   *
   * @param other the container replaced.
   */
  protected Container(final Container other) {
    this.id = other.id;
    this.type = other.type;
  }

  // *******************************************************************************************************************
  // PersistenceListener Overrides
  // *******************************************************************************************************************

  /**
   * Persists the lockers of this container, once its rows are written: the lockers removed from the container are
   * deleted, the others are persisted with their position ({@code container_composition}). Nothing is done when the
   * lockers have not been loaded or set.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   */
  @Override
  public void afterPersist(final DSLContext dslContext) {
    Action.performAll(dslContext, ModelActions.fromLazyLoader(dslContext, lockersLoader));
  }

  /**
   * Deletes the lockers of this container, and their position, before the container itself: the foreign keys of
   * {@code container_composition} would refuse the deletion otherwise.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   */
  @Override
  public void beforeDelete(final DSLContext dslContext) {
    Action.performAll(dslContext,
                      RepositoriesHandler.of(LockersRepository.class).createDeletionActions(dslContext, this));
  }

  // *******************************************************************************************************************
  // ValidatableModel Overrides
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public List<ValidationError> validate(final DSLContext dslContext) {
    final List<ValidationError> errors = new LinkedList<>();
    if (!type.isPresent()) {
      errors.add(new ValidationError("idContainerType", "container.error.containerType.missing"));
    }
    return errors;
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier, {@code null} until the container is persisted. */
  public Id<Container> getId() {
    return id;
  }

  /**
   * Sets the identifier, as the metamodel reads it.
   *
   * @param id the identifier.
   */
  void setId(final Id<Container> id) {
    this.id = id;
  }

  /** @return the reference to the {@link ContainerType}, empty until it is given. */
  public OptionalRef<ContainerType> getType() {
    return type;
  }

  /**
   * Sets the reference to the {@link ContainerType}, as the metamodel reads it.
   *
   * @param type the reference.
   */
  void setType(final OptionalRef<ContainerType> type) {
    this.type = type;
  }

  /** @return the identifier of the {@link ContainerType}, or {@code null}. */
  public Long getIdContainerType() {
    return OptionalRef.valueOf(type);
  }

  /** @return the {@link ContainerType} instance, loaded on the first call, or {@code null}. */
  public ContainerType getContainerType() {
    return type.get().orElse(null);
  }

  /**
   * Sets the identifier of the {@link ContainerType}.
   *
   * @param <C> the real subtype of {@link Container}.
   * @param idContainerType the identifier of the {@link ContainerType}, or {@code null} for none.
   *
   * @return this instance.
   */
  @SuppressWarnings("unchecked")
  public final <C extends Container> C setIdContainerType(final Long idContainerType) {
    type = idContainerType == null ? OptionalRef.empty() : OptionalRef.of(Ref.of(Id.of(idContainerType)));
    return (C) this;
  }

  /**
   * Sets the {@link ContainerType}.
   *
   * @param <C> the real subtype of {@link Container}.
   * @param containerType the {@link ContainerType}; one not persisted yet leaves the container without type.
   *
   * @return this instance.
   */
  @SuppressWarnings("unchecked")
  public final <C extends Container> C setContainerType(final ContainerType containerType) {
    type = containerType.getId() == null ? OptionalRef.empty()
                                         : OptionalRef.of(Ref.to(containerType.getId(), containerType));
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
    return RepositoriesHandler.of(ContainersRepository.class).findAll();
  }

}
