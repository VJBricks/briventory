package repositories;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import jooq.tables.records.ContainerCompositionRecord;
import models.Container;
import models.Locker;
import org.jooq.DSLContext;
import org.jooq.Record3;
import orm.Action;
import orm.DeleteAction;
import orm.DeleteRecordAction;
import orm.ManyModelsLoader;
import orm.Mapper;
import orm.PersistAction1;
import orm.PersistRecordAction;
import orm.Repository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static jooq.tables.ContainerComposition.CONTAINER_COMPOSITION;
import static jooq.tables.Locker.LOCKER;

/**
 * The {@code LockersRepository} handles the database actions on the table {@link jooq.tables.Locker}, the position of
 * each locker in its container coming from the table {@link jooq.tables.ContainerComposition}.
 */
@Singleton
public final class LockersRepository extends Repository<Locker> {

  // *******************************************************************************************************************
  // Instance factory
  // *******************************************************************************************************************
  /** the {@link Mapper} that will create an instance of {@link Locker} from an instance of {@link Record3}. */
  static final Mapper<Record3<Long, Long, Short>, Locker> LOCKER_MAPPER =
      r3 -> new Locker(r3.getValue(LOCKER.ID),
                       r3.getValue(LOCKER.ID_LOCKER_SIZE),
                       r3.getValue(CONTAINER_COMPOSITION.POSITION));

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link LockersRepository}, by injecting the necessary parameters.
   *
   * @param briventoryDB the {@link BriventoryDB} instance.
   */
  @Inject
  public LockersRepository(final BriventoryDB briventoryDB) {
    super(briventoryDB);
  }

  // *******************************************************************************************************************
  // Lazy Loaders Creation
  // *******************************************************************************************************************
  /**
   * Creates the {@link ManyModelsLoader} handling the lazy loading of the lockers of a container. On persistence, the
   * lockers found in the database but no longer in the loader are deleted, and the lockers of the loader are persisted.
   *
   * @param container the {@link Container} whose lockers are loaded.
   *
   * @return an instance of {@link ManyModelsLoader}.
   */
  public ManyModelsLoader<Container, Locker> createLockersLoader(final Container container) {
    return createManyModelsLoader(container, this::findAll, this::createPersistenceActions);
  }

  /**
   * Creates the actions persisting the lockers of a container: the lockers of the database that the container no
   * longer holds (compared by identifier) are deleted with their position, then the lockers held are persisted, then
   * their position in the container is merged. The position records are built when they are performed, once the new
   * lockers have their identifier.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param container the {@link Container} holding the lockers, already persisted.
   * @param lockers the lockers the container holds.
   *
   * @return the {@link Action} instances, in the order they must be performed.
   */
  private List<Action> createPersistenceActions(final DSLContext dslContext,
                                                final Container container,
                                                final List<Locker> lockers) {
    final Set<Long> keptIds = lockers.stream()
                                     .map(Locker::getId)
                                     .filter(Objects::nonNull)
                                     .collect(Collectors.toSet());
    final List<Locker> removedLockers = findAll(dslContext, container)
        .stream()
        .filter(locker -> !keptIds.contains(locker.getId()))
        .toList();
    final List<Action> actions = new LinkedList<>(createDeletionActions(dslContext, container, removedLockers));
    if (!lockers.isEmpty()) {
      actions.add(new PersistAction1<>(this, lockers));
    }
    for (final Locker locker : lockers) {
      actions.add(PersistRecordAction.builtWith(ctx -> createCompositionRecord(ctx, container, locker)));
    }
    return actions;
  }

  /**
   * Creates the actions deleting every locker of a container, and their position, before the container is deleted.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param container the {@link Container} whose lockers are deleted.
   *
   * @return the {@link Action} instances, in the order they must be performed.
   */
  public List<Action> createDeletionActions(final DSLContext dslContext, final Container container) {
    if (container.getId() == null) {
      return List.of();
    }
    return createDeletionActions(dslContext, container, findAll(dslContext, container));
  }

  /**
   * Creates the actions deleting the given lockers of a container: their position first, the foreign keys of
   * {@code container_composition} refusing the deletion of a locker that still has one.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param container the {@link Container} holding the lockers.
   * @param lockers the persisted lockers to delete.
   *
   * @return the {@link Action} instances, in the order they must be performed.
   */
  private List<Action> createDeletionActions(final DSLContext dslContext,
                                             final Container container,
                                             final List<Locker> lockers) {
    final List<Action> actions = new LinkedList<>();
    for (final Locker locker : lockers) {
      actions.add(new DeleteRecordAction<>(createCompositionRecord(dslContext, container, locker)));
    }
    if (!lockers.isEmpty()) {
      actions.add(new DeleteAction<>(this, lockers));
    }
    return actions;
  }

  /**
   * Creates the {@code container_composition} record placing a locker in its container.
   *
   * @param dslContext the {@link DSLContext} the record is attached to.
   * @param container the {@link Container}, persisted.
   * @param locker the {@link Locker}, persisted.
   *
   * @return the {@link ContainerCompositionRecord}; a locker without position is placed at {@code 0}, the default of
   * the column.
   */
  private static ContainerCompositionRecord createCompositionRecord(final DSLContext dslContext,
                                                                    final Container container,
                                                                    final Locker locker) {
    return dslContext.newRecord(CONTAINER_COMPOSITION)
                     .setIdContainer(Id.valueOf(container.getId()))
                     .setIdLocker(locker.getId())
                     .setPosition(locker.getPosition() == null ? 0 : locker.getPosition());
  }

  // *******************************************************************************************************************
  // General Data Retrieval
  // *******************************************************************************************************************
  /**
   * Retrieves a {@link Locker}, with its position in its container.
   *
   * @param id the identifier of the {@link Locker}.
   *
   * @return the {@link Locker}, or {@code null} if no locker matches or if it does not belong to any container.
   */
  public Locker findById(final Long id) {
    return fetchOne(LOCKER_MAPPER,
                    dslContext -> dslContext.select(LOCKER.ID,
                                                    LOCKER.ID_LOCKER_SIZE,
                                                    CONTAINER_COMPOSITION.POSITION)
                                            .from(LOCKER)
                                            .innerJoin(CONTAINER_COMPOSITION)
                                            .on(LOCKER.ID.eq(CONTAINER_COMPOSITION.ID_LOCKER))
                                            .where(LOCKER.ID.eq(id)));
  }

  /**
   * Retrieves the lockers of a container, with their position.
   *
   * @param dslContext the {@link DSLContext}.
   * @param container the {@link Container}.
   *
   * @return the lockers of the container; empty for a container not persisted yet.
   */
  private List<Locker> findAll(final DSLContext dslContext, final Container container) {
    return fetch(LOCKER_MAPPER,
                 dslContext,
                 ctx -> ctx.select(LOCKER.ID,
                                   LOCKER.ID_LOCKER_SIZE,
                                   CONTAINER_COMPOSITION.POSITION)
                           .from(CONTAINER_COMPOSITION)
                           .innerJoin(LOCKER).on(CONTAINER_COMPOSITION.ID_LOCKER.eq(LOCKER.ID))
                           .where(CONTAINER_COMPOSITION.ID_CONTAINER.eq(Id.valueOf(container.getId()))));
  }

}
