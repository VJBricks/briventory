package repositories;

import com.google.inject.Inject;
import database.BriventoryDB;
import models.Locker;
import models.PrivateContainer;
import models.SharedContainer;
import org.jooq.DSLContext;
import org.jooq.Record3;
import org.jooq.ResultQuery;
import org.jooq.lambda.tuple.Tuple;
import org.jooq.lambda.tuple.Tuple2;
import orm.Mapper;
import orm.Repository;

import javax.inject.Singleton;
import java.util.List;

import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_COMPOSITION;
import static jooq.Tables.LOCKER;
import static jooq.Tables.SHARED_CONTAINER;
import static models.SharedContainer.SHARED_CONTAINER_MAPPER;
import static repositories.ContainersRepository.LOCKER_ALIAS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.condition;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.select;

/**
 * The {@code SharedContainersRepository} handles the database actions on the {@link SharedContainer} instances, stored
 * in the tables {@link jooq.tables.Container} and {@link jooq.tables.SharedContainer}. Its package-private queries are
 * also combined with the private ones by the {@link ContainersRepository}.
 */
@Singleton
public final class SharedContainersRepository extends Repository<SharedContainer> {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link SharedContainersRepository}, by injecting the necessary parameters.
   *
   * @param briventoryDB the {@link BriventoryDB} instance.
   */
  @Inject
  public SharedContainersRepository(final BriventoryDB briventoryDB) {
    super(briventoryDB);
  }

  // *******************************************************************************************************************
  // Queries
  // *******************************************************************************************************************
  /**
   * Builds the query of every {@link SharedContainer}, without their lockers, and the mapper of its records.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record3<Long, Long, List<Locker>>, SharedContainer>,
      ResultQuery<Record3<Long, Long, List<Locker>>>> getSharedContainersQuery(
      final DSLContext dslContext) {
    return Tuple.tuple(SHARED_CONTAINER_MAPPER,
                       dslContext.select(CONTAINER.ID,
                                         CONTAINER.ID_CONTAINER_TYPE,
                                         inline((List<Locker>) null).as(LOCKER_ALIAS))
                                 .from(CONTAINER)
                                 .innerJoin(SHARED_CONTAINER).on(CONTAINER.ID.eq(SHARED_CONTAINER.ID_CONTAINER)));
  }

  /**
   * Builds the filtered query of the {@link SharedContainer} instances, without their lockers, and the mapper of its
   * records.
   *
   * @param dslContext the {@link DSLContext}.
   * @param alsoSharedContainers {@code false} to return no shared container at all.
   * @param idContainerType the identifier of the {@link models.ContainerType} to keep, {@code null} for every type.
   * @param idLockerSize the identifier of the size of the lockers the containers must hold, {@code null} for any.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record3<Long, Long, List<Locker>>, SharedContainer>,
      ResultQuery<Record3<Long, Long, List<Locker>>>> getSharedContainersQuery(
      final DSLContext dslContext,
      final boolean alsoSharedContainers,
      final Long idContainerType,
      final Long idLockerSize) {
    return Tuple.tuple(SHARED_CONTAINER_MAPPER,
                       dslContext.select(CONTAINER.ID,
                                         CONTAINER.ID_CONTAINER_TYPE,
                                         inline((List<Locker>) null).as(LOCKER_ALIAS))
                                 .from(CONTAINER)
                                 .innerJoin(SHARED_CONTAINER).on(CONTAINER.ID.eq(SHARED_CONTAINER.ID_CONTAINER))
                                 .where(condition(inline(alsoSharedContainers)))
                                 .and(condition(coalesce(
                                     field(CONTAINER.ID_CONTAINER_TYPE.eq(idContainerType)),
                                     true)))
                                 .and(ContainersRepository.holdsLockerOfSize(idLockerSize)));
  }

  /** @return every {@link SharedContainer}, without their lockers (they will be fetched lazily). */
  public List<SharedContainer> getSharedContainers() {
    return fetch(this::getSharedContainersQuery);
  }

  /**
   * Builds the query of every {@link SharedContainer}, with their lockers, and the mapper of its records.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record3<Long, Long, List<Locker>>,
      SharedContainer>,
      ResultQuery<Record3<Long, Long, List<Locker>>>> getSharedContainersWithLockersQuery(
      final DSLContext dslContext) {
    return Tuple.tuple(SHARED_CONTAINER_MAPPER,
                       dslContext.select(CONTAINER.ID,
                                         CONTAINER.ID_CONTAINER_TYPE,
                                         multiset(
                                             select(LOCKER.ID,
                                                    LOCKER.ID_LOCKER_SIZE,
                                                    CONTAINER_COMPOSITION.POSITION)
                                                 .from(CONTAINER_COMPOSITION)
                                                 .innerJoin(LOCKER).on(CONTAINER_COMPOSITION.ID_LOCKER.eq(LOCKER.ID))
                                                 .where(CONTAINER_COMPOSITION.ID_CONTAINER.eq(CONTAINER.ID))
                                         ).as(LOCKER_ALIAS)
                                          .convertFrom(results -> results.map(LockersRepository.LOCKER_MAPPER::map)))
                                 .from(CONTAINER)
                                 .innerJoin(SHARED_CONTAINER).on(CONTAINER.ID.eq(SHARED_CONTAINER.ID_CONTAINER)));
  }

  /** @return every {@link SharedContainer}, with their lockers fetched by the same query. */
  public List<SharedContainer> getSharedContainersWithLockers() {
    return fetch(this::getSharedContainersWithLockersQuery);
  }

  /**
   * Persists the provided {@link SharedContainer}, in a transaction: the {@code container} record first, then the
   * {@code shared_container} one.
   *
   * @param sharedContainer the {@link SharedContainer} to persist.
   */
  public void persist(final SharedContainer sharedContainer) {
    super.persist(sharedContainer);
  }

  // *******************************************************************************************************************
  // Migration
  // *******************************************************************************************************************
  /**
   * Turns a {@link PrivateContainer} into a {@link SharedContainer}, in a transaction: the {@code private_container}
   * record is deleted, then the {@link SharedContainer} is persisted with the same identifier and type.
   *
   * @param privateContainer the {@link PrivateContainer} to share.
   *
   * @return the resulting {@link SharedContainer}.
   */
  public SharedContainer migrate(final PrivateContainer privateContainer) {
    return migrate(privateContainer::createRecord2,
                   new SharedContainer(privateContainer));
  }

}
