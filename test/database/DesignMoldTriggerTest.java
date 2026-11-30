package database;

import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import static jooq.Tables.DESIGN;
import static jooq.Tables.MOLD;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests of the molds of a design: exactly one of them is current ({@code alternative = false}), at most
 * one by the partial index {@code unique_mold_current_per_design}, at least one by the deferred constraint triggers
 * {@code trg_design_current_mold} (database 0.4.0, function {@code trgfunc_check_design_current_mold}), checked at the
 * commit.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database}. The rows are written through {@link BriventoryDB}, in transactions (Invariant 2).
 * Each test writes designs of its own, whose molds are named after a UUID, and deletes them (their molds by cascade)
 * afterwards.</p>
 */
@DisplayName("Current mold of a design")
class DesignMoldTriggerTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The trigger that checks the current mold. */
  private static final String TRIGGER = "trg_design_current_mold";
  /** The partial index that keeps a single current mold per design. */
  private static final String UNIQUE_CURRENT = "unique_mold_current_per_design";

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The prefix of the molds of the current test. */
  private String prefix;
  /** The identifiers of the designs committed by the current test. */
  private final List<Long> designs = new LinkedList<>();

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Gets the persistence context and the prefix of the molds of the current test. */
  @BeforeEach
  void setUp() {
    briventoryDB = instanceOf(BriventoryDB.class);
    prefix = UUID.randomUUID().toString();
  }

  /** Deletes the designs of the current test, their molds with them. */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(dslContext -> dslContext.deleteFrom(DESIGN).where(DESIGN.ID.in(designs))
                                                              .execute());
  }

  // *******************************************************************************************************************
  // Helpers
  // *******************************************************************************************************************

  /**
   * Inserts a design.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   *
   * @return the identifier of the design.
   */
  private long insertDesign(final DSLContext dslContext) {
    final long id = dslContext.insertInto(DESIGN).defaultValues().returning(DESIGN.ID).fetchSingle().getId();
    designs.add(id);
    return id;
  }

  /**
   * Inserts a mold of a design.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idDesign the identifier of the design.
   * @param name the name of the mold, prefixed by the one of the test.
   * @param alternative {@code true} for a former mold.
   */
  private void insertMold(final DSLContext dslContext, final long idDesign, final String name,
                          final boolean alternative) {
    dslContext.insertInto(MOLD, MOLD.ID_DESIGN, MOLD.MOLD_ID, MOLD.ALTERNATIVE)
              .values(idDesign, prefix + name, alternative)
              .execute();
  }

  /**
   * Commits a design with a current mold {@code a} and an alternative mold {@code b}.
   *
   * @return the identifier of the design.
   */
  private long commitDesign() {
    return briventoryDB.produceInTransaction(dslContext -> {
      final long idDesign = insertDesign(dslContext);
      insertMold(dslContext, idDesign, "a", false);
      insertMold(dslContext, idDesign, "b", true);
      return idDesign;
    });
  }

  /**
   * Gives the current mold of a design.
   *
   * @param idDesign the identifier of the design.
   *
   * @return the names of its current molds, without the prefix of the test.
   */
  private List<String> currentMolds(final long idDesign) {
    return briventoryDB.produceInConnection(
        dslContext -> dslContext.select(MOLD.MOLD_ID).from(MOLD)
                                .where(MOLD.ID_DESIGN.eq(idDesign).and(MOLD.ALTERNATIVE.isFalse()))
                                .fetch(MOLD.MOLD_ID)
                                .stream()
                                .map(name -> name.substring(prefix.length()))
                                .toList());
  }

  /**
   * Asserts that a transaction is refused by the trigger {@value #TRIGGER}.
   *
   * @param transaction the transaction.
   */
  private static void assertRefused(final Executable transaction) {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, TRIGGER, transaction);
  }

  // *******************************************************************************************************************
  // Valid transactions
  // *******************************************************************************************************************

  /** A design with a current mold and an alternative one is accepted. */
  @Test
  void designWithCurrentMoldCommits() {
    assertEquals(List.of("a"), currentMolds(commitDesign()));
  }

  /** The current mold changes when the former one becomes alternative first, in the same transaction. */
  @Test
  void changeOfCurrentMoldCommits() {
    final long idDesign = commitDesign();
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.update(MOLD).set(MOLD.ALTERNATIVE, true).where(MOLD.MOLD_ID.eq(prefix + "a")).execute();
      dslContext.update(MOLD).set(MOLD.ALTERNATIVE, false).where(MOLD.MOLD_ID.eq(prefix + "b")).execute();
    });
    assertEquals(List.of("b"), currentMolds(idDesign));
  }

  /** The deletion of a design deletes its molds by cascade, and is accepted. */
  @Test
  void designDeletionCommits() {
    final long idDesign = commitDesign();
    briventoryDB.consumeInTransaction(dslContext -> dslContext.deleteFrom(DESIGN).where(DESIGN.ID.eq(idDesign))
                                                              .execute());
    assertEquals(List.of(), currentMolds(idDesign));
  }

  // *******************************************************************************************************************
  // Refused transactions
  // *******************************************************************************************************************

  /** A design without mold is refused. */
  @Test
  void designWithoutMoldRefused() {
    assertRefused(() -> briventoryDB.consumeInTransaction(this::insertDesign));
  }

  /** A design with alternative molds only is refused. */
  @Test
  void designWithoutCurrentMoldRefused() {
    assertRefused(() -> briventoryDB.consumeInTransaction(dslContext -> {
      final long idDesign = insertDesign(dslContext);
      insertMold(dslContext, idDesign, "a", true);
    }));
  }

  /** Deleting the current mold of a design is refused; the design keeps it. */
  @Test
  void currentMoldDeletionRefused() {
    final long idDesign = commitDesign();
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.deleteFrom(MOLD).where(MOLD.MOLD_ID.eq(prefix + "a")).execute()));
    assertEquals(List.of("a"), currentMolds(idDesign));
  }

  /** Making the current mold alternative, without another current one, is refused. */
  @Test
  void currentMoldMadeAlternativeRefused() {
    final long idDesign = commitDesign();
    assertRefused(() -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.update(MOLD).set(MOLD.ALTERNATIVE, true).where(MOLD.ID_DESIGN.eq(idDesign))
                                .execute()));
  }

  /** A second current mold is refused at once by the partial index. */
  @Test
  void secondCurrentMoldRefused() {
    final long idDesign = commitDesign();
    CommitRefusals.assertRefused(CommitRefusals.UNIQUE_VIOLATION, UNIQUE_CURRENT,
                                 () -> briventoryDB.consumeInTransaction(
                                     dslContext -> insertMold(dslContext, idDesign, "c", false)));
  }

}
