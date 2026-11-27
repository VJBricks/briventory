package repositories;

import database.BriventoryDB;
import models.Account;
import models.Container;
import org.jooq.Condition;
import org.jooq.Name;
import org.jooq.impl.DSL;
import orm.Repository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_COMPOSITION;
import static jooq.Tables.LOCKER;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.selectOne;

/**
 * The {@code ContainersRepository} handles the database actions common to every {@link Container}, private or shared:
 * the queries combine, with a {@code UNION ALL}, the ones of the {@link PrivateContainersRepository} and of the
 * {@link SharedContainersRepository}.
 */
@Singleton
public final class ContainersRepository extends Repository<Container> {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /**
   * The alias used in the {@link org.jooq.impl.DSL#multiset} sub-queries, when they concern lockers.
   */
  static final Name LOCKER_ALIAS = DSL.unquotedName("locker");

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /**
   * The injected instance of {@link PrivateContainersRepository}.
   */
  private final PrivateContainersRepository privateContainersRepository;
  /**
   * The injected instance of {@link SharedContainersRepository}.
   */
  private final SharedContainersRepository sharedContainersRepository;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link ContainersRepository}.
   *
   * @param briventoryDB                the {@link BriventoryDB}.
   * @param privateContainersRepository the {@link PrivateContainersRepository} instance.
   * @param sharedContainersRepository  the {@link SharedContainersRepository} instance.
   */
  @Inject
  public ContainersRepository(final BriventoryDB briventoryDB,
                              final PrivateContainersRepository privateContainersRepository,
                              final SharedContainersRepository sharedContainersRepository) {
    super(briventoryDB);
    this.privateContainersRepository = privateContainersRepository;
    this.sharedContainersRepository = sharedContainersRepository;
  }

  // *******************************************************************************************************************
  // Deletion
  // *******************************************************************************************************************
  /**
   * Deletes the provided {@link Container}, in a transaction.
   *
   * @param container the {@link Container} to delete.
   */
  public void delete(final Container container) {
    super.deleteInTransaction(container);
  }

  // *******************************************************************************************************************
  // Containers retrieval
  // *******************************************************************************************************************
  /** @return every {@link Container}, private and shared, without their lockers (they will be fetched lazily). */
  public List<Container> getAll() {
    return unionAll(privateContainersRepository::getPrivateContainersQuery,
        sharedContainersRepository::getSharedContainersQuery);
  }

  /** @return every {@link Container}, private and shared, with their lockers fetched by the same query. */
  public List<Container> getContainersWithLockers() {
    return unionAll(privateContainersRepository::getPrivateContainersWithLockersQuery,
        sharedContainersRepository::getSharedContainersWithLockersQuery);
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
   * Searches the containers matching the provided filters, each container once, with or without lockers.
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
    return unionAll(dslContext -> privateContainersRepository.getPrivateContainersQuery(dslContext,
            account,
            alsoPrivateContainers,
            idContainerType,
            idLockerSize),
        dslContext -> sharedContainersRepository.getSharedContainersQuery(dslContext,
            alsoSharedContainers,
            idContainerType,
            idLockerSize));
  }

}
