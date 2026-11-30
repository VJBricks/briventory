package repositories;

import database.BriventoryDB;
import models.PrivateContainer;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

/**
 * The {@code PrivateContainersRepository} is the repository of vORM of the {@link PrivateContainer} instances, stored
 * in the tables {@link jooq.tables.Container} and {@link jooq.tables.PrivateContainer}. Its generated base changes a
 * container of another kind into a private one ({@code changeType}).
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

}
