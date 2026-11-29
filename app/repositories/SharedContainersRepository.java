package repositories;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import models.PrivateContainer;
import models.SharedContainer;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

import static jooq.Tables.PRIVATE_CONTAINER;

/**
 * The {@code SharedContainersRepository} is the repository of vORM of the {@link SharedContainer} instances, stored in
 * the tables {@link jooq.tables.Container} and {@link jooq.tables.SharedContainer}.
 */
@Singleton
public final class SharedContainersRepository extends SharedContainersRepositoryBase {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link SharedContainersRepository}, by injecting the necessary parameters.
   *
   * @param briventoryDB             the {@link BriventoryDB} instance.
   * @param containerTypesRepository the repository loading the types of the containers.
   */
  @Inject
  public SharedContainersRepository(final BriventoryDB briventoryDB,
                                    final ContainerTypesRepository containerTypesRepository) {
    super(briventoryDB, containerTypesRepository);
  }

  // *******************************************************************************************************************
  // Retrieval
  // *******************************************************************************************************************

  /** @return every {@link SharedContainer}, with their lockers loaded. */
  public List<SharedContainer> getSharedContainersWithLockers() {
    return ContainersRepository.withLockers(findAll());
  }

  // *******************************************************************************************************************
  // Migration
  // *******************************************************************************************************************

  /**
   * Turns a {@link PrivateContainer} into a {@link SharedContainer}, in a transaction: the {@code private_container}
   * row is deleted, then the {@link SharedContainer} is persisted with the same identifier and type (the partition of
   * the containers is checked at the commit).
   *
   * @param privateContainer the {@link PrivateContainer} to share.
   *
   * @return the resulting {@link SharedContainer}.
   */
  public SharedContainer migrate(final PrivateContainer privateContainer) {
    final SharedContainer sharedContainer = new SharedContainer(privateContainer);
    persistenceContext().consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(PRIVATE_CONTAINER)
                .where(PRIVATE_CONTAINER.ID_CONTAINER.eq(Id.valueOf(privateContainer.getId())))
                .execute();
      persist(dslContext, sharedContainer);
    });
    return sharedContainer;
  }

}
