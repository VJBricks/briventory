package repositories;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import models.Container;
import models.Locker;
import org.jooq.DSLContext;
import org.jooq.Record4;
import orm.Action;
import orm.DeleteAction;
import orm.ManyModelsLoader;
import orm.Mapper;
import orm.PersistAction1;
import orm.Repository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static jooq.tables.Locker.LOCKER;

/**
 * The {@code LockersRepository} handles the database actions on the table {@link jooq.tables.Locker}: the lockers of a
 * container, each with its position in it. A locker never exists without its container: it is written and deleted by
 * the lockers loader of its container only.
 */
@Singleton
public final class LockersRepository extends Repository<Locker> {

  // *******************************************************************************************************************
  // Instance factory
  // *******************************************************************************************************************
  /** the {@link Mapper} that will create an instance of {@link Locker} from an instance of {@link Record4}. */
  static final Mapper<Record4<Long, Long, Long, Short>, Locker> LOCKER_MAPPER =
      r4 -> new Locker(r4.getValue(LOCKER.ID),
                       r4.getValue(LOCKER.ID_CONTAINER),
                       r4.getValue(LOCKER.ID_LOCKER_SIZE),
                       r4.getValue(LOCKER.POSITION));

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
   * longer holds (compared by identifier) are deleted, then the lockers held are persisted, given the container and,
   * when they have none, their rank in the list as position.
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
    final List<Action> actions = new LinkedList<>(createDeletionActions(removedLockers));
    short rank = 0;
    for (final Locker locker : lockers) {
      locker.setIdContainer(Id.valueOf(container.getId()));
      if (locker.getPosition() == null) {
        locker.setPosition(rank);
      }
      rank++;
    }
    if (!lockers.isEmpty()) {
      actions.add(new PersistAction1<>(this, lockers));
    }
    return actions;
  }

  /**
   * Creates the actions deleting every locker of a container, before the container is deleted.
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
    return createDeletionActions(findAll(dslContext, container));
  }

  /**
   * Creates the action deleting the given lockers.
   *
   * @param lockers the persisted lockers to delete.
   *
   * @return the {@link Action} instances: none for no locker.
   */
  private List<Action> createDeletionActions(final List<Locker> lockers) {
    final List<Action> actions = new LinkedList<>();
    if (!lockers.isEmpty()) {
      actions.add(new DeleteAction<>(this, lockers));
    }
    return actions;
  }

  // *******************************************************************************************************************
  // General Data Retrieval
  // *******************************************************************************************************************
  /**
   * Retrieves a {@link Locker}, with its container and its position in it.
   *
   * @param id the identifier of the {@link Locker}.
   *
   * @return the {@link Locker}, or {@code null} if no locker matches.
   */
  public Locker findById(final Long id) {
    return fetchOne(LOCKER_MAPPER,
                    dslContext -> dslContext.select(LOCKER.ID,
                                                    LOCKER.ID_CONTAINER,
                                                    LOCKER.ID_LOCKER_SIZE,
                                                    LOCKER.POSITION)
                                            .from(LOCKER)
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
                 ctx -> ctx.select(LOCKER.ID, LOCKER.ID_CONTAINER, LOCKER.ID_LOCKER_SIZE, LOCKER.POSITION)
                           .from(LOCKER)
                           .where(LOCKER.ID_CONTAINER.eq(Id.valueOf(container.getId())))
                           .orderBy(LOCKER.POSITION));
  }

}
