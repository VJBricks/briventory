package models;

import ch.varani.vorm.Column;
import ch.varani.vorm.Entity;
import ch.varani.vorm.Extends;
import repositories.PrivateContainersRepository;

import java.util.List;

/**
 * The {@code PrivateContainer} class is a {@link Container} owned by a single {@link Account}. It is stored in the
 * table {@code container}, and in the table {@code private_container}, a child of it, that holds the owner.
 */
@Entity(value = jooq.tables.PrivateContainer.class, repository = PrivateContainersRepository.class)
@Extends(Container.class)
public final class PrivateContainer extends Container {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier of the {@link Account}, owning this container. */
  @Column
  private Long idAccount;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /** Creates an empty private container, which the metamodel of vORM fills from the database. */
  PrivateContainer() {
    super();
  }

  /**
   * Creates an existing {@link PrivateContainer}.
   *
   * @param id the identifier of the container.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   * @param lockers the {@link List} of {@link Locker} instances, or {@code null} if they have not been fetched yet.
   * @param idAccount the identifier of the {@link Account} owning this container.
   */
  public PrivateContainer(final long id, final long idContainerType, final List<Locker> lockers, final long idAccount) {
    super(id, idContainerType, lockers);
    this.idAccount = idAccount;
  }

  /**
   * Creates a new {@link PrivateContainer}, not persisted yet.
   *
   * @param containerType the {@link ContainerType} of the new container.
   * @param account the {@link Account} owning the new container; it must have been persisted.
   */
  public PrivateContainer(final ContainerType containerType, final Account account) {
    super(containerType);
    this.idAccount = account.getId();
  }

  /**
   * Creates the {@link PrivateContainer} that will replace a {@link SharedContainer}, keeping its identifier and its
   * {@link ContainerType}. It is used to migrate the shared containers to an account.
   *
   * @param sharedContainer the {@link SharedContainer} to migrate.
   * @param account the {@link Account} that will own the container.
   */
  public PrivateContainer(final SharedContainer sharedContainer, final Account account) {
    super(sharedContainer);
    this.idAccount = account.getId();
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

  /** @return the identifier of the {@link Account} owning this container. */
  public Long getIdAccount() {
    return idAccount;
  }

  /**
   * Sets the identifier of the {@link Account}, owning this container.
   *
   * @param idAccount the identifier of the {@link Account}, owning this container.
   *
   * @return this instance.
   */
  public PrivateContainer setIdAccount(final Long idAccount) {
    this.idAccount = idAccount;
    return this;
  }

}
