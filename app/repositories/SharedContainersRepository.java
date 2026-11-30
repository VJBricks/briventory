package repositories;

import database.BriventoryDB;
import models.SharedContainer;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

/**
 * The {@code SharedContainersRepository} is the repository of vORM of the {@link SharedContainer} instances, stored in
 * the tables {@link jooq.tables.Container} and {@link jooq.tables.SharedContainer}. Its generated base changes a
 * container of another kind into a shared one ({@code changeType}).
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

}
