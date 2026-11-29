package repositories;

import database.BriventoryDB;
import models.Account;
import models.Container;
import org.jooq.Condition;
import org.jooq.impl.DSL;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_COMPOSITION;
import static jooq.Tables.LOCKER;
import static jooq.Tables.PRIVATE_CONTAINER;
import static jooq.Tables.SHARED_CONTAINER;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.condition;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.selectOne;

/**
 * The {@code ContainersRepository} is the repository of vORM of every {@link Container}, private or shared: its reads
 * are polymorphic (the table {@code container} left joined with its children, each row giving the container of its
 * kind), and it persists and deletes a container of either kind.
 */
@Singleton
public final class ContainersRepository extends ContainersRepositoryBase {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link ContainersRepository}.
   *
   * @param briventoryDB             the {@link BriventoryDB}.
   * @param containerTypesRepository the repository loading the types of the containers.
   */
  @Inject
  public ContainersRepository(final BriventoryDB briventoryDB,
                              final ContainerTypesRepository containerTypesRepository) {
    super(briventoryDB, containerTypesRepository);
  }

  // *******************************************************************************************************************
  // Containers retrieval
  // *******************************************************************************************************************

  /**
   * Loads the lockers of containers, read without them.
   *
   * @param containers the containers.
   * @param <C>        the kind of the containers.
   *
   * @return the containers, their lockers loaded.
   */
  static <C extends Container> List<C> withLockers(final List<C> containers) {
    containers.forEach(Container::getLockers);
    return containers;
  }

  /** @return every {@link Container}, private and shared, with their lockers loaded. */
  public List<Container> getContainersWithLockers() {
    return withLockers(findAll());
  }

  /**
   * The condition keeping the containers that hold a locker of the given size, written as an {@code EXISTS}: a join on
   * the lockers would drop the containers without lockers and list the others once per locker.
   *
   * @param idLockerSize the identifier of the {@link models.LockerSize}, or {@code null} to keep every container.
   *
   * @return the {@link Condition} on {@code container}.
   */
  static Condition holdsLockerOfSize(final Long idLockerSize) {
    if (idLockerSize == null) {
      return noCondition();
    }
    return DSL.exists(selectOne().from(CONTAINER_COMPOSITION)
                             .innerJoin(LOCKER).on(CONTAINER_COMPOSITION.ID_LOCKER.eq(LOCKER.ID))
                             .where(CONTAINER_COMPOSITION.ID_CONTAINER.eq(CONTAINER.ID))
                             .and(LOCKER.ID_LOCKER_SIZE.eq(idLockerSize)));
  }

  /**
   * Searches the containers matching the provided filters, each container once, without their lockers.
   *
   * @param account the {@link Account} whose private containers are searched.
   * @param alsoSharedContainers {@code true} to include the shared containers, otherwise {@code false}.
   * @param alsoPrivateContainers {@code true} to include the private containers of {@code account}, otherwise
   * {@code false}.
   * @param idContainerType the identifier of the {@link models.ContainerType} to match, or {@code null} for any type.
   * @param idLockerSize the identifier of the {@link models.LockerSize} that a locker of the container must have, or
   * {@code null} for any size (the containers without lockers included).
   *
   * @return the {@link List} of matching {@link Container} instances, without their lockers.
   */
  public List<Container> findAll(final Account account,
                                 final boolean alsoSharedContainers,
                                 final boolean alsoPrivateContainers,
                                 final Long idContainerType,
                                 final Long idLockerSize) {
    final Condition privateOnes = PRIVATE_CONTAINER.ID_ACCOUNT.eq(account.getId())
                                                              .and(condition(inline(alsoPrivateContainers)));
    final Condition sharedOnes = SHARED_CONTAINER.ID_CONTAINER.isNotNull()
                                                              .and(condition(inline(alsoSharedContainers)));
    return findAll(privateOnes.or(sharedOnes)
                              .and(condition(coalesce(field(CONTAINER.ID_CONTAINER_TYPE.eq(idContainerType)),
                                                      inline(true))))
                              .and(holdsLockerOfSize(idLockerSize)));
  }

}
