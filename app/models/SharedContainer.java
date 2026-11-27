package models;

import jooq.tables.records.ContainerRecord;
import jooq.tables.records.SharedContainerRecord;
import org.jooq.DSLContext;
import org.jooq.Record3;
import orm.Mapper;
import orm.models.PersistableModel2;

import java.util.List;

import static jooq.Tables.SHARED_CONTAINER;

/**
 * The {@code SharedContainer} class is a {@link Container} shared by every account of the <em>Briventory</em>
 * instance. It is stored in the table {@code container}, and referenced by the table {@code shared_container}.
 */
public final class SharedContainer
    extends Container
    implements PersistableModel2<SharedContainer, ContainerRecord, SharedContainerRecord> {

  // *******************************************************************************************************************
  // Instance factory
  // *******************************************************************************************************************
  /**
   * the {@link Mapper} that will create an instance of {@link SharedContainer} from an instance of {@link Record3}.
   */
  public static final Mapper<Record3<Long, Long, List<Locker>>, SharedContainer> SHARED_CONTAINER_MAPPER =
      r3 -> new SharedContainer(r3.value1(), r3.value2(), r3.value3());

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a {@link SharedContainer} with the provided lockers.
   *
   * @param id the identifier of the container.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   * @param lockers the lockers held by the container, {@code null} when they have not been fetched yet.
   */
  private SharedContainer(final long id, final long idContainerType,
                          final List<Locker> lockers) {
    super(id, idContainerType, lockers);
  }

  /**
   * Creates an existing {@link SharedContainer}, whose lockers have not been fetched yet.
   *
   * @param id the identifier of the container.
   * @param idContainerType the identifier of the corresponding {@link ContainerType}.
   */
  SharedContainer(final long id, final long idContainerType) {
    this(id, idContainerType, null);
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
   * Creates the {@link SharedContainer} that will replace a {@link PrivateContainer}, keeping its identifier and its
   * {@link ContainerType}. It is used to migrate the containers of an account when they become shared.
   *
   * @param privateContainer the {@link PrivateContainer} to migrate.
   */
  public SharedContainer(final PrivateContainer privateContainer) {
    super(privateContainer.getId(), privateContainer.getContainerType());
  }

  // *******************************************************************************************************************
  // PersistableModel2 Overrides
  // *******************************************************************************************************************

  @Override
  public SharedContainerRecord createRecord2(final DSLContext dslContext) {
    final SharedContainerRecord sharedContainerRecord = dslContext.newRecord(SHARED_CONTAINER);
    return sharedContainerRecord.setIdContainer(getId());
  }

  @Override
  public void refresh2(final SharedContainerRecord sharedContainerRecord) { /* Nothing to do */ }

}
