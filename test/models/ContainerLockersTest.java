package models;

import ch.varani.vorm.Id;
import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import jupiter.TestResources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import orm.ModelLoader;
import play.i18n.MessagesApi;
import play.test.Helpers;
import repositories.AccountsRepository;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;
import repositories.LockerSizesRepository;
import repositories.LockersRepository;
import repositories.PrivateContainersRepository;
import repositories.SharedContainersRepository;

import java.util.LinkedList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the lockers of a {@link Container}: their persistence with their container and their position
 * ({@code locker}), the removal of one of them, the refusal of a container without locker, the deletion of a
 * container holding lockers, and the search of containers by
 * {@link ContainersRepository#findAll(Account, boolean, boolean, Long, Long)}.
 * <p>The tests run against the shared Play application and the PostgreSQL database of the test configuration (see
 * {@link J5WithApplication}). Each test persists a {@link ContainerType} and a {@link LockerSize} of its own, with
 * random dimensions, and only judges and deletes the containers of that type: the tests are independent and may run
 * concurrently. They read the administrators of the fixtures, hence the read lock on
 * {@link TestResources#ACCOUNTS}.</p>
 */
@DisplayName("Lockers of a container")
@ResourceLock(value = TestResources.ACCOUNTS, mode = ResourceAccessMode.READ)
class ContainerLockersTest extends J5WithApplication {

  /** The position of the first locker of a container. */
  private static final short FIRST_POSITION = 1;
  /** The position of the second locker of a container. */
  private static final short SECOND_POSITION = 2;
  /** The maximum amount of lockers of the container type of the tests. */
  private static final short MAX_LOCKERS = 10;
  /** The upper bound of the random dimensions of the locker sizes, in centimetres. */
  private static final double MAX_DIMENSION = 1000.0;

  /** The injected {@link ContainersRepository}. */
  private ContainersRepository containersRepository;
  /** The injected {@link SharedContainersRepository}. */
  private SharedContainersRepository sharedContainersRepository;
  /** The injected {@link ContainerTypesRepository}. */
  private ContainerTypesRepository containerTypesRepository;
  /** The injected {@link LockerSizesRepository}. */
  private LockerSizesRepository lockerSizesRepository;
  /** The injected {@link AccountsRepository}. */
  private AccountsRepository accountsRepository;

  /** The {@link ContainerType} of the containers created by the current test. */
  private ContainerType containerType;
  /** The {@link LockerSize} of the lockers created by the current test. */
  private LockerSize lockerSize;
  /** The other sizes of lockers created by the current test, deleted after its containers. */
  private final List<LockerSize> otherSizes = new LinkedList<>();

  /** Injects the repositories, and persists the {@link ContainerType} and the {@link LockerSize} of the test. */
  @BeforeEach
  void setUp() {
    containersRepository = instanceOf(ContainersRepository.class);
    sharedContainersRepository = instanceOf(SharedContainersRepository.class);
    containerTypesRepository = instanceOf(ContainerTypesRepository.class);
    lockerSizesRepository = instanceOf(LockerSizesRepository.class);
    accountsRepository = instanceOf(AccountsRepository.class);

    containerType = new ContainerType("ContainerLockersTest " + UUID.randomUUID(), (short) 1, MAX_LOCKERS, "%d");
    containerTypesRepository.persist(containerType);
    lockerSize = new LockerSize("ContainerLockersTest " + UUID.randomUUID(), randomDimension(), randomDimension(),
                                randomDimension());
    lockerSizesRepository.persist(lockerSize);
  }

  /** Deletes the containers of the type of the test (with their lockers), then the locker sizes and the type. */
  @AfterEach
  void tearDown() {
    ownContainers(containersRepository.findAll()).forEach(containersRepository::delete);
    otherSizes.forEach(lockerSizesRepository::delete);
    lockerSizesRepository.delete(lockerSize);
    containerTypesRepository.delete(containerType);
  }

  /** @return a random dimension, so that the locker sizes of concurrent tests never collide on their dimensions. */
  private static double randomDimension() {
    return 1 + ThreadLocalRandom.current().nextDouble(MAX_DIMENSION);
  }

  /**
   * Keeps the containers of the type of the current test.
   *
   * @param containers the containers to filter.
   * @param <C> the type of the containers.
   *
   * @return the containers of the type of the current test.
   */
  private <C extends Container> List<C> ownContainers(final List<C> containers) {
    return containers.stream()
                     .filter(container -> Id.valueOf(containerType.getId()).equals(container.getIdContainerType()))
                     .toList();
  }

  /**
   * Creates a locker of the size of the test.
   *
   * @param position the position of the locker in its container.
   *
   * @return the new {@link Locker}, not persisted.
   */
  private Locker newLocker(final short position) {
    return newLocker(position, lockerSize);
  }

  /**
   * Creates a locker of the given size.
   *
   * @param position the position of the locker in its container.
   * @param size the {@link LockerSize} of the locker.
   *
   * @return the new {@link Locker}, not persisted.
   */
  private static Locker newLocker(final short position, final LockerSize size) {
    final Locker locker = new Locker();
    locker.setIdLockerSize(Id.valueOf(size.getId()));
    locker.setPosition(position);
    return locker;
  }

  /**
   * Persists a new {@link SharedContainer} of the type of the test, holding the given lockers.
   *
   * @param lockers the lockers of the container.
   *
   * @return the persisted container.
   */
  private SharedContainer persistSharedContainer(final List<Locker> lockers) {
    final SharedContainer sharedContainer = new SharedContainer(containerType);
    sharedContainer.setLockers(lockers);
    sharedContainersRepository.persist(sharedContainer);
    return sharedContainer;
  }

  /**
   * Reads the shared container of the given identifier from the database, with its lockers.
   *
   * @param id the identifier of the container.
   *
   * @return the container read from the database.
   */
  private SharedContainer reload(final Id<Container> id) {
    return sharedContainersRepository.getSharedContainersWithLockers().stream()
                                     .filter(container -> container.getId().equals(id))
                                     .findFirst()
                                     .orElseThrow();
  }

  /** A new {@link LockerSize} is persisted: it gets an identifier. */
  @Test
  @DisplayName("A new locker size gets an identifier")
  void lockerSizeIsPersisted() {
    assertNotNull(lockerSize.getId());
  }

  /** A new container persisted with two lockers is read back with both lockers, at their positions. */
  @Test
  @DisplayName("A container is persisted with its lockers and their positions")
  void containerPersistsItsLockers() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION),
                                                                     newLocker(SECOND_POSITION)));

    final List<Locker> lockers = reload(container.getId()).getLockers();
    assertEquals(2, lockers.size());
    assertTrue(lockers.stream().allMatch(locker -> Id.valueOf(lockerSize.getId()).equals(locker.getIdLockerSize())));
    assertEquals(List.of(FIRST_POSITION, SECOND_POSITION),
                 lockers.stream().map(Locker::getPosition).sorted().toList());
  }

  /** Removing one of the two lockers of a container keeps the other one, with its identifier. */
  @Test
  @DisplayName("Removing a locker keeps the other one, with its identifier")
  void removingALockerKeepsTheOtherOne() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION),
                                                                     newLocker(SECOND_POSITION)));
    final SharedContainer reloaded = reload(container.getId());
    final Locker kept = reloaded.getLockers().stream()
                                .filter(locker -> locker.getPosition() == FIRST_POSITION)
                                .findFirst()
                                .orElseThrow();

    reloaded.setLockers(new LinkedList<>(List.of(kept)));
    sharedContainersRepository.persist(reloaded);

    final List<Locker> lockers = reload(container.getId()).getLockers();
    assertEquals(1, lockers.size());
    assertEquals(kept.getId(), lockers.getFirst().getId());
  }

  /** A container holding lockers can be deleted, and its lockers with it. */
  @Test
  @DisplayName("A container holding lockers is deleted with its lockers")
  void containerWithLockersIsDeleted() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION)));
    assertDoesNotThrow(() -> containersRepository.delete(container));
    assertTrue(lockerSizesRepository.getUnused().stream()
                                    .anyMatch(size -> lockerSize.getId().equals(size.getId())),
               "no locker uses the size of the test any more");
  }

  /**
   * A private container of the administrator of the fixtures, persisted with a locker, is listed with its locker by
   * the queries fetching the lockers with the containers.
   */
  @Test
  @DisplayName("A private container is listed with its lockers")
  void privateContainerIsListedWithItsLockers() {
    final Account administrator = accountsRepository.getAdministrators().getFirst();
    final PrivateContainer container = new PrivateContainer(containerType, administrator);
    container.setLockers(List.of(newLocker(FIRST_POSITION)));
    instanceOf(PrivateContainersRepository.class).persist(container);

    final PrivateContainer listed = instanceOf(PrivateContainersRepository.class)
        .getPrivateContainersWithLockers().stream()
        .filter(c -> c.getId().equals(container.getId()))
        .findFirst()
        .orElseThrow();
    assertEquals(1, listed.getLockers().size());
    assertEquals(1, containersRepository.getContainersWithLockers().stream()
                                        .filter(c -> c.getId().equals(container.getId()))
                                        .mapToInt(c -> c.getLockers().size())
                                        .sum());
  }

  /**
   * Removing every locker of a container is refused at the commit ({@code trg_container_lockers}, its type requiring
   * one at least): the container keeps its locker.
   */
  @Test
  @DisplayName("Removing every locker is refused")
  void removingEveryLocker() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION)));
    final SharedContainer reloaded = reload(container.getId());

    reloaded.setLockers(new LinkedList<>());
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, "trg_container_lockers",
                                 () -> sharedContainersRepository.persist(reloaded));

    assertEquals(1, reload(container.getId()).getLockers().size());
  }

  /** A container persisted without locker is refused at the commit, its type requiring one at least. */
  @Test
  @DisplayName("A container without locker is refused")
  void containerWithoutLockerIsRefused() {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, "trg_container_lockers",
                                 () -> persistSharedContainer(List.of()));
    assertTrue(ownContainers(containersRepository.findAll()).isEmpty());
  }

  /** A locker given without position is placed at the default position, {@code 0}, and found by its identifier. */
  @Test
  @DisplayName("A locker without position is placed at 0, and found by its identifier")
  void lockerWithoutPosition() {
    final Locker locker = new Locker();
    locker.setIdLockerSize(Id.valueOf(lockerSize.getId()));
    persistSharedContainer(List.of(locker));

    final Locker found = instanceOf(LockersRepository.class).findById(locker.getId());
    assertEquals(locker.getId(), found.getId());
    assertEquals((short) 0, found.getPosition());
  }

  /** A container never persisted has no locker to delete. */
  @Test
  @DisplayName("A container never persisted has no locker to delete")
  void newContainerHasNoLockerToDelete() {
    assertTrue(instanceOf(LockersRepository.class).createDeletionActions(null, new SharedContainer(containerType))
                                                  .isEmpty());
  }

  /** The loader of the locker sizes fetches a size by its identifier. */
  @Test
  @DisplayName("The loader of the locker sizes fetches a size")
  void lockerSizeLoader() {
    final ModelLoader<Long, LockerSize> loader = lockerSizesRepository.createModelLoader();
    loader.setKey(Id.valueOf(lockerSize.getId()));

    assertEquals(lockerSize.getName(), loader.getValue().getName());
  }

  /** The list of containers shows the name of the type of each container, read from the database. */
  @Test
  @DisplayName("The list of containers shows the name of their type")
  void containersListShowsTheirType() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION)));
    final List<Container> own = ownContainers(Container.getAll());
    assertEquals(1, own.stream().filter(c -> c.getId().equals(container.getId())).count());

    final String html = views.html.storage.containers.render(own, instanceOf(MessagesApi.class)
        .preferred(Helpers.fakeRequest().build())).body();
    assertTrue(html.contains(containerType.getName()), "the name of the type is shown");
  }

  /** The search without filter lists a container whatever the size of its lockers, once. */
  @Test
  @DisplayName("The search without filter lists a container whatever the size of its lockers")
  void searchListsAContainerWithoutLockers() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION, persistOtherSize())));
    final List<Container> found = search(null);
    assertEquals(1, found.stream().filter(c -> c.getId().equals(container.getId())).count());
  }

  /** The search lists a container holding two lockers once, not once per locker. */
  @Test
  @DisplayName("The search lists a container with several lockers once")
  void searchListsAContainerOnce() {
    final SharedContainer container = persistSharedContainer(List.of(newLocker(FIRST_POSITION),
                                                                     newLocker(SECOND_POSITION)));
    final List<Container> found = search(null);
    assertEquals(1, found.stream().filter(c -> c.getId().equals(container.getId())).count());
  }

  /** The search by locker size lists the containers holding a locker of that size only. */
  @Test
  @DisplayName("The search by locker size keeps the containers holding that size")
  void searchByLockerSize() {
    final SharedContainer withLocker = persistSharedContainer(List.of(newLocker(FIRST_POSITION)));
    final SharedContainer otherSize = persistSharedContainer(List.of(newLocker(FIRST_POSITION, persistOtherSize())));

    final List<Container> found = search(Id.valueOf(lockerSize.getId()));
    assertEquals(1, found.stream().filter(c -> c.getId().equals(withLocker.getId())).count());
    assertTrue(found.stream().noneMatch(c -> c.getId().equals(otherSize.getId())));
  }

  /**
   * Persists another {@link LockerSize}, deleted by {@link #tearDown()} once the containers of the test are.
   *
   * @return the persisted size.
   */
  private LockerSize persistOtherSize() {
    final LockerSize otherSize = new LockerSize("ContainerLockersTest " + UUID.randomUUID(), randomDimension(),
                                                randomDimension(), randomDimension());
    lockerSizesRepository.persist(otherSize);
    otherSizes.add(otherSize);
    return otherSize;
  }

  /**
   * Searches the shared and private containers of the type of the test, for the first administrator of the fixtures.
   *
   * @param idLockerSize the identifier of the locker size to match, or {@code null} for any size.
   *
   * @return the containers found, of the type of the test.
   */
  private List<Container> search(final Long idLockerSize) {
    final Account account = accountsRepository.getAdministrators().getFirst();
    return containersRepository.findAll(account, true, true, Id.valueOf(containerType.getId()), idLockerSize);
  }

}
