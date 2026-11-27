package models;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import jupiter.J5WithApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the {@link ContainerType} model: persistence and deletion through the {@link ContainerTypesRepository}, and
 * validation of its name, of its minimal and maximal amounts of lockers and of its number formatting (including the
 * labels produced).
 * <p>The tests run against the shared Play application started by the JUnit extension (see {@link J5WithApplication});
 * {@link #containerTypesAdditionAndRemoval()} needs the PostgreSQL database of the test configuration to be running and
 * initialized; it judges only the container types it creates.
 */
class ContainerTypeTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Test data
  // *******************************************************************************************************************
  /** The minimal amount of lockers of the valid {@link ContainerType} created before each test. */
  private static final short DEFAULT_MIN_LOCKERS = 3;
  /** The maximal amount of lockers of the valid {@link ContainerType} created before each test. */
  private static final short DEFAULT_MAX_LOCKERS = 9;
  /** An invalid, negative, maximal amount of lockers. */
  private static final short NEGATIVE_MAX_LOCKERS = -2;
  /** The amount of container types persisted by {@link #containerTypesAdditionAndRemoval()}. */
  private static final int CREATED_CONTAINER_TYPES = 3;
  /** The number given to {@link ContainerType#getLabel(int)} to check the formatting of the labels. */
  private static final int LABEL_NUMBER = 13;

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************
  /** The injected {@link ContainersRepository} instance. */
  private ContainersRepository containersRepository;
  /** The injected {@link ContainerTypesRepository} instance. */
  private ContainerTypesRepository containerTypesRepository;
  /** The injected {@link BriventoryDB} instance. */
  private BriventoryDB briventoryDB;

  // *******************************************************************************************************************
  // Global test methods.
  // *******************************************************************************************************************

  /** A valid {@link ContainerType}, not persisted, recreated before each test and altered by the validation tests. */
  private ContainerType containerType;

  /**
   * Injects the repositories and the {@link BriventoryDB} on the first call, and creates a valid {@link ContainerType}.
   */
  @BeforeEach
  public void setUp() {
    assertDoesNotThrow(() -> {
      if (containersRepository == null) {
        containersRepository = instanceOf(ContainersRepository.class);
      }
      assertNotNull(containersRepository);

      if (containerTypesRepository == null) {
        containerTypesRepository = instanceOf(ContainerTypesRepository.class);
      }
      assertNotNull(containerTypesRepository);

      if (briventoryDB == null) {
        briventoryDB = instanceOf(BriventoryDB.class);
      }
      assertNotNull(briventoryDB);
    });

    containerType = new ContainerType("Foo",
                                      DEFAULT_MIN_LOCKERS,
                                      DEFAULT_MAX_LOCKERS,
                                      "%d");
    assertNotNull(containerType);
    assertTrue(containerTypesRepository.validate(containerType).isEmpty());
  }

  /**
   * Three container types are persisted one by one, each one being listed once persisted; once deleted, none of them
   * is listed any more. The names carry a UUID and only the identifiers of these types are judged, so that the test
   * runs beside the other tests.
   */
  @Test
  void containerTypesAdditionAndRemoval() {
    assertDoesNotThrow(() -> {
      final String suffix = " " + UUID.randomUUID();
      final List<ContainerType> created = List.of(
          new ContainerType("Stanley small lockers" + suffix, (short) 1, (short) 3, "%04d"),
          new ContainerType("Stanley big lockers" + suffix, (short) 1, (short) 4, "%04d"),
          new ContainerType("Rotho Clear Box" + suffix, (short) 3, (short) 9, "Box%03d"));

      final List<Id<ContainerType>> ids = new ArrayList<>();
      for (final ContainerType containerTypeToPersist : created) {
        containerTypesRepository.persist(containerTypeToPersist);
        ids.add(containerTypeToPersist.getId());
        assertEquals(ids.size(), listedAmong(ids));
      }
      assertEquals(CREATED_CONTAINER_TYPES, listedAmong(ids));

      created.forEach(containerTypesRepository::delete);

      assertEquals(0, listedAmong(ids));
    });
  }

  /**
   * Counts the listed container types whose identifier is one of the given ones.
   *
   * @param ids the identifiers looked for.
   *
   * @return the amount of listed container types having one of these identifiers.
   */
  private long listedAmong(final List<Id<ContainerType>> ids) {
    return containerTypesRepository.findAll().stream().filter(type -> ids.contains(type.getId())).count();
  }

  /**
   * A {@code null}, empty or blank name produces exactly the error {@code containerType.error.name.blank}; a non-blank
   * name is valid.
   */
  @Test
  void containerTypeNameValidity() {
    containerType.setName(null);
    var errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.name.blank", errors.get(0).message());

    containerType.setName("");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.name.blank", errors.get(0).message());

    containerType.setName("             ");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.name.blank", errors.get(0).message());

    containerType.setName("Foo");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(0, errors.size());
    assertEquals("Foo", containerType.getName());
  }

  /**
   * A minimal amount of lockers of zero or less produces exactly the error {@code
   * containerType.error.minLockers.invalid}; a positive amount is valid.
   */
  @Test
  void containerTypeMinLockersValidity() {
    containerType.setMinLockers((short) 0);
    var errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.minLockers.invalid", errors.get(0).message());

    containerType.setMinLockers((short) -1);
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.minLockers.invalid", errors.get(0).message());

    containerType.setMinLockers(DEFAULT_MIN_LOCKERS);
    errors = containerTypesRepository.validate(containerType);
    assertEquals(0, errors.size());
    assertEquals(DEFAULT_MIN_LOCKERS, containerType.getMinLockers());
  }

  /**
   * A maximal amount of lockers equal to the minimal one is valid; lower or negative, it produces exactly the error
   * {@code containerType.error.maxLockers.invalid}.
   */
  @Test
  void containerTypeMaxLockersValidity() {
    containerType.setMaxLockers(DEFAULT_MIN_LOCKERS);
    var errors = containerTypesRepository.validate(containerType);
    assertEquals(0, errors.size());

    containerType.setMaxLockers((short) 2);
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.maxLockers.invalid", errors.get(0).message());

    containerType.setMaxLockers(NEGATIVE_MAX_LOCKERS);
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.maxLockers.invalid", errors.get(0).message());

    containerType.setMaxLockers(DEFAULT_MAX_LOCKERS);
    errors = containerTypesRepository.validate(containerType);
    assertEquals(0, errors.size());
    assertEquals(DEFAULT_MAX_LOCKERS, containerType.getMaxLockers());
  }

  /**
   * A {@code null}, empty or blank number formatting produces {@code containerType.error.numberFormatting.blank}; a
   * format without a single integer conversion produces {@code containerType.error.numberFormatting.invalid}; a valid
   * format produces the expected labels.
   */
  @Test
  void containerTypeNumberFormattingValidity() {
    containerType.setNumberFormatting(null);
    var errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.blank", errors.get(0).message());

    containerType.setNumberFormatting("");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.blank", errors.get(0).message());

    containerType.setNumberFormatting("             ");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.blank", errors.get(0).message());

    containerType.setNumberFormatting("foo");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.invalid", errors.get(0).message());

    containerType.setNumberFormatting("%");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.invalid", errors.get(0).message());

    containerType.setNumberFormatting("%f");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(1, errors.size());
    assertEquals("containerType.error.numberFormatting.invalid", errors.get(0).message());

    containerType.setNumberFormatting("%d");
    errors = containerTypesRepository.validate(containerType);
    assertEquals(0, errors.size());
    assertEquals("%d", containerType.getNumberFormatting());
    assertEquals("13", containerType.getLabel(LABEL_NUMBER));

    containerType.setNumberFormatting("Box%04d");
    assertEquals("Box%04d", containerType.getNumberFormatting());
    assertEquals("Box0013", containerType.getLabel(LABEL_NUMBER));
  }

}
