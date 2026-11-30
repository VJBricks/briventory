package models;

import ch.varani.vorm.Entity;
import ch.varani.vorm.Extends;
import repositories.SharedContainersRepository;

/**
 * The {@code SharedContainer} class is a {@link Container} shared by every account of the <em>Briventory</em>
 * instance. It is stored in the table {@code container}, and in the table {@code shared_container}, a child of it.
 */
@Entity(value = jooq.tables.SharedContainer.class, repository = SharedContainersRepository.class)
@Extends(Container.class)
public final class SharedContainer extends Container {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty shared container, which the metamodel of vORM fills from the database. */
  SharedContainer() {
    super();
  }

  /**
   * Creates an existing {@link SharedContainer}, whose lockers have not been fetched yet.
   *
   * @param id the identifier of the container.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   */
  SharedContainer(final long id, final long idContainerType) {
    super(id, idContainerType, null);
  }

  /**
   * Creates a new {@link SharedContainer}, not persisted yet.
   *
   * @param containerType the {@link ContainerType} of the new container.
   */
  public SharedContainer(final ContainerType containerType) {
    super(containerType);
  }

  /**
   * Creates the {@link SharedContainer} that replaces a container of another kind, keeping its identifier and its
   * {@link ContainerType}: the new type given to the change of subtype of vORM,
   * {@code sharedContainersRepository.changeType(container, SharedContainer::new)}.
   *
   * @param container the {@link Container} replaced, persisted.
   */
  public SharedContainer(final Container container) {
    super(container);
  }

}
