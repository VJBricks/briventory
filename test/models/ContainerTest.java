package models;

import ch.varani.vorm.Id;
import jupiter.J5WithApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.AccountsRepository;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;
import repositories.PrivateContainersRepository;
import repositories.SharedContainersRepository;

import java.util.List;
import java.util.UUID;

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
 * administrator. Each test persists a {@link ContainerType} of its own, and only judges and deletes the containers of
 * that type: the tests are independent of each other and of the other test classes, and may run concurrently.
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

  /** Injects the repositories, and persists the {@link ContainerType} of the current test, named after a UUID. */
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
    });
  }

  /** Deletes the containers of the {@link ContainerType} of the current test, then that type. */
  @AfterEach
  public void tearDown() {
    ownContainers(containersRepository.getAll()).forEach(containersRepository::delete);
    containerTypesRepository.delete(containerType);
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
  private static boolean holds(final List<? extends Container> containers, final long id) {
    return containers.stream().anyMatch(container -> container.getId() == id);
  }

  /**
   * A new {@link SharedContainer} is persisted (it gets an identifier and is listed), then deleted (it is no longer
   * listed).
   */
  @Test
  void sharedContainerInsert() {
    assertTrue(ownContainers(sharedContainersRepository.getSharedContainers()).isEmpty());
    final SharedContainer sharedContainer = new SharedContainer(containerType);
    sharedContainersRepository.persist(sharedContainer);
    assertNotNull(sharedContainer.getId());
    assertEquals(1, ownContainers(sharedContainersRepository.getSharedContainers()).size());
    containersRepository.delete(sharedContainer);
    assertTrue(ownContainers(sharedContainersRepository.getSharedContainers()).isEmpty());
  }

  /** Without any container created, the list of every container holds none of the type of the test. */
  @Test
  void containersGetAll() {
    assertTrue(ownContainers(containersRepository.getAll()).isEmpty());
  }

  /**
   * A persisted {@link SharedContainer} migrated to an administrator becomes a {@link PrivateContainer} with the same
   * identifier, and is no longer listed among the shared containers.
   */
  @Test
  void sharedToPrivateMigration() {
    final Account account = accountsRepository.getAdministrators().getFirst();
    final SharedContainer sharedContainer = new SharedContainer(containerType);
    sharedContainersRepository.persist(sharedContainer);
    final long idSharedContainer = sharedContainer.getId();
    final PrivateContainer privateContainer = privateContainersRepository.migrate(sharedContainer, account);
    assertNotNull(privateContainer);
    assertEquals(idSharedContainer, privateContainer.getId());
    assertFalse(holds(sharedContainersRepository.getSharedContainers(), idSharedContainer));
    assertTrue(holds(privateContainersRepository.getPrivateContainers(), idSharedContainer));
  }

  /**
   * A persisted {@link PrivateContainer} of an administrator migrated to a {@link SharedContainer} keeps its
   * identifier, and is no longer listed among the private containers.
   */
  @Test
  void privateToSharedMigration() {
    final Account account = accountsRepository.getAdministrators().getFirst();
    final PrivateContainer privateContainer = new PrivateContainer(containerType, account);
    privateContainersRepository.persist(privateContainer);
    final long idPrivateContainer = privateContainer.getId();
    final SharedContainer sharedContainer = sharedContainersRepository.migrate(privateContainer);
    assertNotNull(sharedContainer);
    assertEquals(idPrivateContainer, sharedContainer.getId());
    assertTrue(holds(sharedContainersRepository.getSharedContainers(), idPrivateContainer));
    assertFalse(holds(privateContainersRepository.getPrivateContainers(), idPrivateContainer));
  }

}
