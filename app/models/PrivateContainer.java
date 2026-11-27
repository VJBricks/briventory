package models;

import jooq.tables.records.ContainerRecord;
import jooq.tables.records.PrivateContainerRecord;
import org.jooq.DSLContext;
import orm.models.PersistableModel2;
import play.data.validation.ValidationError;

import java.util.Collections;
import java.util.List;

import static jooq.Tables.PRIVATE_CONTAINER;

/**
 * The {@code PrivateContainer} class is a {@link Container} owned by a single {@link Account}. It is stored in the
 * table {@code container}, and referenced by the table {@code private_container} that holds the owner.
 */
public final class PrivateContainer
    extends Container
    implements PersistableModel2<PrivateContainer, ContainerRecord, PrivateContainerRecord> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The identifier of the {@link Account}, owning this container. */
  private Long idAccount;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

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
    super(sharedContainer.getId(), sharedContainer.getContainerType());
    this.idAccount = account.getId();
  }

  // *******************************************************************************************************************
  // PersistableModel1 Overrides
  // *******************************************************************************************************************

  @Override
  public PrivateContainerRecord createRecord2(final DSLContext dslContext) {
    final PrivateContainerRecord privateContainerRecord = dslContext.newRecord(PRIVATE_CONTAINER);
    return privateContainerRecord.setIdContainer(getId())
                                 .setIdAccount(idAccount);
  }

  @Override
  public void refresh2(final PrivateContainerRecord privateContainerRecord) { /* Nothing to do */ }

  // *******************************************************************************************************************
  // ValidatableModel Overrides
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public List<ValidationError> validate(final DSLContext dslContext) {
    return Collections.emptyList();
  }

  // *******************************************************************************************************************
  // Getters & Setters
  // *******************************************************************************************************************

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
