package repositories;

import com.google.inject.Inject;
import database.BriventoryDB;
import models.Account;
import models.Locker;
import models.PrivateContainer;
import models.SharedContainer;
import org.jooq.DSLContext;
import org.jooq.Record4;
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
import static jooq.Tables.PRIVATE_CONTAINER;
import static repositories.ContainersRepository.LOCKER_ALIAS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.condition;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.select;

/**
 * The {@code PrivateContainersRepository} handles the database actions on the {@link PrivateContainer} instances,
 * stored in the tables {@link jooq.tables.Container} and {@link jooq.tables.PrivateContainer}. Its package-private
 * queries are also combined with the shared ones by the {@link ContainersRepository}.
 */
@Singleton
public final class PrivateContainersRepository extends Repository<PrivateContainer> {

  // *******************************************************************************************************************
  // Instance factory
  // *******************************************************************************************************************
  /**
   * the {@link Mapper} that will create an instance of {@link PrivateContainer} from an instance of {@link Record4}.
   */
  private static final Mapper<Record4<Long, Long, List<Locker>, Long>, PrivateContainer> PRIVATE_CONTAINER_MAPPER =
      r4 -> new PrivateContainer(r4.getValue(CONTAINER.ID),
                                 r4.getValue(CONTAINER.ID_CONTAINER_TYPE),
                                 r4.value3(),
                                 r4.getValue(PRIVATE_CONTAINER.ID_ACCOUNT));

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link PrivateContainersRepository}, by injecting the necessary parameters.
   *
   * @param briventoryDB the {@link BriventoryDB} instance.
   */
  @Inject
  public PrivateContainersRepository(final BriventoryDB briventoryDB) {
    super(briventoryDB);
  }

  /**
   * Persists the provided {@link PrivateContainer}, in a transaction: the {@code container} record first, then the
   * {@code private_container} one.
   *
   * @param privateContainer the {@link PrivateContainer} to persist.
   */
  public void persist(final PrivateContainer privateContainer) {
    super.persist(privateContainer);
  }

  // *******************************************************************************************************************
  // Migration
  // *******************************************************************************************************************
  /**
   * Turns a {@link SharedContainer} into a {@link PrivateContainer} owned by the provided {@link Account}, in a
   * transaction: the {@code shared_container} record is deleted, then the {@link PrivateContainer} is persisted with
   * the same identifier and type.
   *
   * @param sharedContainer the {@link SharedContainer} to make private.
   * @param account the {@link Account} that will own the container.
   *
   * @return the resulting {@link PrivateContainer}.
   */
  public PrivateContainer migrate(final SharedContainer sharedContainer, final Account account) {
    return migrate(sharedContainer::createRecord2,
                   new PrivateContainer(sharedContainer, account));
  }

  /**
   * Builds the query of the {@link PrivateContainer} instances of every account, without their lockers, and the
   * mapper of its records.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record4<Long, Long, List<Locker>, Long>,
      PrivateContainer>,
      ResultQuery<Record4<Long, Long, List<Locker>, Long>>> getPrivateContainersQuery(
      final DSLContext dslContext) {
    return Tuple.tuple(PRIVATE_CONTAINER_MAPPER,
                       dslContext.select(CONTAINER.ID,
                                         CONTAINER.ID_CONTAINER_TYPE,
                                         inline((List<Locker>) null).as(LOCKER_ALIAS),
                                         PRIVATE_CONTAINER.ID_ACCOUNT)
                                 .from(CONTAINER)
                                 .innerJoin(PRIVATE_CONTAINER).on(CONTAINER.ID.eq(PRIVATE_CONTAINER.ID_CONTAINER)));
  }

  /**
   * Builds the filtered query of the {@link PrivateContainer} instances of an account, without their lockers, and the
   * mapper of its records.
   *
   * @param dslContext the {@link DSLContext}.
   * @param account the {@link Account} owning the containers.
   * @param alsoPrivateContainer {@code false} to return no private container at all.
   * @param idContainerType the identifier of the {@link models.ContainerType} to keep, {@code null} for every type.
   * @param idLockerSize the identifier of the size of the lockers the containers must hold, {@code null} for any.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record4<Long, Long, List<Locker>, Long>,
      PrivateContainer>,
      ResultQuery<Record4<Long, Long, List<Locker>, Long>>> getPrivateContainersQuery(
      final DSLContext dslContext,
      final Account account,
      final boolean alsoPrivateContainer,
      final Long idContainerType,
      final Long idLockerSize) {
    return Tuple.tuple(PRIVATE_CONTAINER_MAPPER,
                       dslContext.select(CONTAINER.ID,
                                         CONTAINER.ID_CONTAINER_TYPE,
                                         inline((List<Locker>) null).as(LOCKER_ALIAS),
                                         PRIVATE_CONTAINER.ID_ACCOUNT)
                                 .from(CONTAINER)
                                 .innerJoin(PRIVATE_CONTAINER).on(CONTAINER.ID.eq(PRIVATE_CONTAINER.ID_CONTAINER))
                                 .where(PRIVATE_CONTAINER.ID_ACCOUNT.eq(account.getId()))
                                 .and(condition(inline(alsoPrivateContainer)))
                                 .and(condition(coalesce(
                                     field(CONTAINER.ID_CONTAINER_TYPE.eq(idContainerType)),
                                     inline(true))))
                                 .and(ContainersRepository.holdsLockerOfSize(idLockerSize)));
  }

  /**
   * Returns the {@link PrivateContainer} instances of every account, without their lockers (they will be fetched
   * lazily).
   *
   * @return every {@link PrivateContainer}.
   */
  public List<PrivateContainer> getPrivateContainers() {
    return fetch(this::getPrivateContainersQuery);
  }

  /**
   * Builds the query of the {@link PrivateContainer} instances of every account, with their lockers, and the mapper
   * of its records.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the mapper and the query.
   */
  Tuple2<Mapper<Record4<Long, Long, List<Locker>, Long>,
      PrivateContainer>,
      ResultQuery<Record4<Long, Long, List<Locker>, Long>>> getPrivateContainersWithLockersQuery(
      final DSLContext dslContext) {
    return Tuple.tuple(PRIVATE_CONTAINER_MAPPER,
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

                                          .convertFrom(results -> results.map(LockersRepository.LOCKER_MAPPER::map)),
                                         PRIVATE_CONTAINER.ID_ACCOUNT)
                                 .from(CONTAINER)
                                 .innerJoin(PRIVATE_CONTAINER).on(CONTAINER.ID.eq(PRIVATE_CONTAINER.ID_CONTAINER)));
  }

  /** @return the {@link PrivateContainer} instances of every account, with their lockers fetched by the same query. */
  public List<PrivateContainer> getPrivateContainersWithLockers() {
    return fetch(this::getPrivateContainersWithLockersQuery);
  }

}
