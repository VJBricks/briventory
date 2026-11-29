package repositories;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import models.Account;
import models.PrivateContainer;
import models.SharedContainer;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

import static jooq.Tables.SHARED_CONTAINER;

/**
 * The {@code PrivateContainersRepository} is the repository of vORM of the {@link PrivateContainer} instances, stored
 * in the tables {@link jooq.tables.Container} and {@link jooq.tables.PrivateContainer}.
 */
@Singleton
public final class PrivateContainersRepository extends PrivateContainersRepositoryBase {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link PrivateContainersRepository}, by injecting the necessary parameters.
   *
   * @param briventoryDB             the {@link BriventoryDB} instance.
   * @param containerTypesRepository the repository loading the types of the containers.
   */
  @Inject
  public PrivateContainersRepository(final BriventoryDB briventoryDB,
                                     final ContainerTypesRepository containerTypesRepository) {
    super(briventoryDB, containerTypesRepository);
  }

  // *******************************************************************************************************************
  // Retrieval
  // *******************************************************************************************************************

  /** @return the {@link PrivateContainer} instances of every account, with their lockers loaded. */
  public List<PrivateContainer> getPrivateContainersWithLockers() {
    return ContainersRepository.withLockers(findAll());
  }

  // *******************************************************************************************************************
  // Migration
  // *******************************************************************************************************************

  /**
   * Turns a {@link SharedContainer} into a {@link PrivateContainer} owned by the provided {@link Account}, in a
   * transaction: the {@code shared_container} row is deleted, then the {@link PrivateContainer} is persisted with the
   * same identifier and type (the partition of the containers is checked at the commit).
   *
   * @param sharedContainer the {@link SharedContainer} to make private.
   * @param account the {@link Account} that will own the container.
   *
   * @return the resulting {@link PrivateContainer}.
   */
  public PrivateContainer migrate(final SharedContainer sharedContainer, final Account account) {
    final PrivateContainer privateContainer = new PrivateContainer(sharedContainer, account);
    persistenceContext().consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(SHARED_CONTAINER)
                .where(SHARED_CONTAINER.ID_CONTAINER.eq(Id.valueOf(sharedContainer.getId())))
                .execute();
      persist(dslContext, privateContainer);
    });
    return privateContainer;
  }

}
