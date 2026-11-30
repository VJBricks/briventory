package models;

import ch.varani.vorm.Id;
import jupiter.J5WithApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.AccountsRepository;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;
import repositories.LockerSizesRepository;
import repositories.PrivateContainersRepository;
import repositories.SharedContainersRepository;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the persistence of {@link Container} instances: insertion and deletion of a {@link
 * SharedContainer}, listing of every container, and migrations between {@link SharedContainer} and {@link
 * PrivateContainer} (the identifier being kept).
 * <p>The tests run against the shared Play application started by the JUnit extension (see {@link J5WithApplication}),
 * so they need the PostgreSQL database of the test configuration to be running, initialized, and with at least one
 * administrator. Each test persists a {@link ContainerType} and a {@link LockerSize} of its own (each container holds a
 * locker of that size, its type requiring exactly one), and only judges and deletes the containers of that type: the
 * tests are independent of each other and of the other test classes, and may run concurrently.
 */
class ContainerTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************
  /** The injected {@link ContainersRepository} instance. */
  private ContainersRepository containersRepository;
  /** The injected {@link SharedContainersRepository} instance. */
  private SharedContainersRepository sharedContainersRepository;
  /** The injected {@link PrivateContainersRepository} instance. */
  private PrivateContainersRepository privateContainersRepository;
  /** The injected {@link ContainerTypesRepository} instance. */
  private ContainerTypesRepository containerTypesRepository;
  /** The injected {@link AccountsRepository} instance. */
  private AccountsRepository accountsRepository;

  // *******************************************************************************************************************
  // Global test methods.
  // *******************************************************************************************************************

  /** The {@link ContainerType} of the containers created by the current test, persisted by {@link #setUp()}. */
  private ContainerType containerType;
  /** The {@link LockerSize} of the locker of each container of the current test, persisted by {@link #setUp()}. */
  private LockerSize lockerSize;
  /** The injected {@link LockerSizesRepository} instance. */
  private LockerSizesRepository lockerSizesRepository;

  /**
   * Injects the repositories, and persists the {@link ContainerType} and the {@link LockerSize} of the current test,
   * named after a UUID, the size with random dimensions.
   */
  @BeforeEach
  public void setUp() {
    assertDoesNotThrow(() -> {
      containersRepository = instanceOf(ContainersRepository.class);
      sharedContainersRepository = instanceOf(SharedContainersRepository.class);
      privateContainersRepository = instanceOf(PrivateContainersRepository.class);
      containerTypesRepository = instanceOf(ContainerTypesRepository.class);
      accountsRepository = instanceOf(AccountsRepository.class);

      containerType = new ContainerType("ContainerTest " + UUID.randomUUID(), (short) 1, (short) 1, "%d");
      containerTypesRepository.persist(containerType);
      assertNotNull(containerType.getId());
      lockerSizesRepository = instanceOf(LockerSizesRepository.class);
      final double dimension = 1 + ThreadLocalRandom.current().nextDouble();
      lockerSize = new LockerSize("ContainerTest " + UUID.randomUUID(), dimension, dimension, dimension);
      lockerSizesRepository.persist(lockerSize);
    });
  }

  /** Deletes the containers of the {@link ContainerType} of the current test, then its locker size and its type. */
  @AfterEach
  public void tearDown() {
    ownContainers(containersRepository.findAll()).forEach(containersRepository::delete);
    lockerSizesRepository.delete(lockerSize);
    containerTypesRepository.delete(containerType);
  }

  /** @return a new locker of the size of the current test, the only one its container holds. */
  private Locker newLocker() {
    final Locker locker = new Locker();
    locker.setIdLockerSize(Id.valueOf(lockerSize.getId()));
    return locker;
  }

  /**
   * Keeps the containers of the {@link ContainerType} of the current test.
   *
   * @param containers the containers to filter.
   * @param <C> the type of the containers.
   *
   * @return the containers of the type of the current test, in their order.
   */
  private <C extends Container> List<C> ownContainers(final List<C> containers) {
    return containers.stream()
                     .filter(container -> Id.valueOf(containerType.getId()).equals(container.getIdContainerType()))
                     .toList();
  }

  /**
   * Tells whether a list of containers holds the container of the given identifier.
   *
   * @param containers the containers.
   * @param id the identifier looked for.
   *
   * @return {@code true} if one of the containers has that identifier.
   */
  private static boolean holds(final List<? extends Container> containers, final Id<Container> id) {
    return containers.stream().anyMatch(container -> container.getId().equals(id));
  }

  /**
   * A new {@link SharedContainer} is persisted (it gets an identifier and is listed), then deleted (it is no longer
   * listed).
   */
  @Test
  void sharedContainerInsert() {
    assertTrue(ownContainers(sharedContainersRepository.findAll()).isEmpty());
    final SharedContainer sharedContainer = new SharedContainer(containerType).setLockers(List.of(newLocker()));
    sharedContainersRepository.persist(sharedContainer);
    assertNotNull(sharedContainer.getId());
    assertEquals(1, ownContainers(sharedContainersRepository.findAll()).size());
    containersRepository.delete(sharedContainer);
    assertTrue(ownContainers(sharedContainersRepository.findAll()).isEmpty());
  }

  /** Without any container created, the list of every container holds none of the type of the test. */
  @Test
  void containersGetAll() {
    assertTrue(ownContainers(containersRepository.findAll()).isEmpty());
  }

  /**
   * A persisted {@link SharedContainer} changed into a {@link PrivateContainer} of an administrator
   * ({@code changeType}) keeps its identifier, and is no longer listed among the shared containers.
   */
  @Test
  void sharedToPrivateMigration() {
    final Account account = accountsRepository.getAdministrators().getFirst();
    final SharedContainer sharedContainer = new SharedContainer(containerType).setLockers(List.of(newLocker()));
    sharedContainersRepository.persist(sharedContainer);
    final Id<Container> idSharedContainer = sharedContainer.getId();
    final PrivateContainer privateContainer = privateContainersRepository.changeType(
        sharedContainer, container -> new PrivateContainer(container, account));
    assertNotNull(privateContainer);
    assertEquals(idSharedContainer, privateContainer.getId());
    assertFalse(holds(sharedContainersRepository.findAll(), idSharedContainer));
    assertTrue(holds(privateContainersRepository.findAll(), idSharedContainer));
  }

  /**
   * A persisted {@link PrivateContainer} of an administrator changed into a {@link SharedContainer}
   * ({@code changeType}) keeps its identifier, and is no longer listed among the private containers.
   */
  @Test
  void privateToSharedMigration() {
    final Account account = accountsRepository.getAdministrators().getFirst();
    final PrivateContainer privateContainer = new PrivateContainer(containerType, account)
        .setLockers(List.of(newLocker()));
    privateContainersRepository.persist(privateContainer);
    final Id<Container> idPrivateContainer = privateContainer.getId();
    final SharedContainer sharedContainer =
        sharedContainersRepository.changeType(privateContainer, SharedContainer::new);
    assertNotNull(sharedContainer);
    assertEquals(idPrivateContainer, sharedContainer.getId());
    assertTrue(holds(sharedContainersRepository.findAll(), idPrivateContainer));
    assertFalse(holds(privateContainersRepository.findAll(), idPrivateContainer));
  }

}
