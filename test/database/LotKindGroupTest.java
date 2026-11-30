package database;

import ch.varani.vorm.PersistenceContext;
import ch.varani.vorm.testkit.InheritanceGroupContract;
import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static jooq.Tables.COLOR;
import static jooq.Tables.DESIGN;
import static jooq.Tables.GEAR;
import static jooq.Tables.LOT;
import static jooq.Tables.MINIFIGURE;
import static jooq.Tables.MINIFIGURE_PARTS;
import static jooq.Tables.MOC;
import static jooq.Tables.MOLD;
import static jooq.Tables.OFFICIAL_SET;
import static jooq.Tables.PART;
import static jooq.Tables.SET;
import static jooq.Tables.SET_LOTS;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests of the lots (database 0.4.0): the partition {@code {part, set, gear, minifigure}} of {@code lot}
 * ({@code trg_inheritance_group_lot_kind}) and the partition {@code {official_set, moc}} of {@code set}
 * ({@code trg_inheritance_group_set_kind}), both enforced at the commit by the generic function
 * {@code trgfunc_check_inheritance_group}, and the content of a set and of a minifigure, counted by positive amounts.
 * Besides its own tests, it runs the inheritance test contract of vORM ({@link InheritanceGroupContract}) on the
 * partition of the lots, and its nested class {@link SetKind} on the partition of the sets.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database}. The rows are written through {@link BriventoryDB}, in transactions (Invariant 2).
 * Each test writes a colour, a design and its mold of its own, named after a UUID (and, for the parts of the
 * contract, an alternative mold each), and the lots it needs, and deletes
 * them all afterwards.</p>
 */
@DisplayName("Lots and their kinds")
class LotKindGroupTest extends J5WithApplication implements InheritanceGroupContract {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The trigger of the partition of the lots. */
  private static final String LOT_KIND = "trg_inheritance_group_lot_kind";
  /** The trigger of the partition of the sets. */
  private static final String SET_KIND = "trg_inheritance_group_set_kind";
  /** The number of an official set of the tests. */
  private static final int SET_NUMBER = 10_294;
  /** An amount of the content of a set or a minifigure. */
  private static final int AMOUNT = 4;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The colour of the parts of the current test. */
  private long idColor;
  /** The design of the parts of the current test. */
  private long idDesign;
  /** The current mold of the design of the current test. */
  private String moldId;
  /**
   * The lots committed by the current test, in the order of their creation; the scenarios of the contract, run
   * concurrently, add theirs.
   */
  private final List<Long> lots = new CopyOnWriteArrayList<>();

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Creates the colour, the design and the mold of the current test. */
  @BeforeEach
  void setUp() {
    briventoryDB = instanceOf(BriventoryDB.class);
    moldId = UUID.randomUUID().toString();
    briventoryDB.consumeInTransaction(dslContext -> {
      idColor = dslContext.insertInto(COLOR).defaultValues().returning(COLOR.ID).fetchSingle().getId();
      idDesign = dslContext.insertInto(DESIGN).defaultValues().returning(DESIGN.ID).fetchSingle().getId();
      dslContext.insertInto(MOLD, MOLD.ID_DESIGN, MOLD.MOLD_ID, MOLD.ALTERNATIVE)
                .values(idDesign, moldId, false)
                .execute();
    });
  }

  /**
   * Deletes the lots of the current test, the most recent first (a set before its content), then its colour and
   * design.
   */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(dslContext -> {
      for (final Long idLot : lots.reversed()) {
        dslContext.deleteFrom(LOT).where(LOT.ID.eq(idLot)).execute();
      }
      dslContext.deleteFrom(DESIGN).where(DESIGN.ID.eq(idDesign)).execute();
      dslContext.deleteFrom(COLOR).where(COLOR.ID.eq(idColor)).execute();
    });
  }

  // *******************************************************************************************************************
  // InheritanceGroupContract Implementation
  // *******************************************************************************************************************

  /** {@inheritDoc} */
  @Override
  public PersistenceContext persistenceContext() {
    return briventoryDB;
  }

  /** {@inheritDoc} */
  @Override
  public Table<?> parent() {
    return LOT;
  }

  /** {@inheritDoc} */
  @Override
  public String trigger() {
    return LOT_KIND;
  }

  /** {@inheritDoc} */
  @Override
  public Object insertParent(final DSLContext dslContext) {
    return insertLot(dslContext);
  }

  /**
   * {@inheritDoc} A part is of the colour of the test and of an alternative mold of its own (the scenarios run
   * concurrently, and a part is unique by its colour and its mold); a set is an official one.
   */
  @Override
  public void insertChild(final DSLContext dslContext, final Table<?> child, final Object key) {
    if (child.equals(PART)) {
      final String alternative = UUID.randomUUID().toString();
      dslContext.insertInto(MOLD, MOLD.ID_DESIGN, MOLD.MOLD_ID, MOLD.ALTERNATIVE)
                .values(idDesign, alternative, true)
                .execute();
      dslContext.insertInto(PART, PART.ID_LOT, PART.ID_COLOR, PART.ID_DESIGN, PART.MOLD_ID)
                .values((Long) key, idColor, idDesign, alternative)
                .execute();
    } else if (child.equals(SET)) {
      insertSet(dslContext, (Long) key);
      insertOfficialSet(dslContext, (Long) key);
    } else {
      InheritanceGroupContract.super.insertChild(dslContext, child, key);
    }
  }

  // *******************************************************************************************************************
  // Helpers
  // *******************************************************************************************************************

  /**
   * Inserts a lot, without kind.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   *
   * @return the identifier of the lot.
   */
  private long insertLot(final DSLContext dslContext) {
    final long idLot = dslContext.insertInto(LOT).defaultValues().returning(LOT.ID).fetchSingle().getId();
    lots.add(idLot);
    return idLot;
  }

  /**
   * Makes a lot a part, of the colour and the mold of the test.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idLot the identifier of the lot.
   */
  private void insertPart(final DSLContext dslContext, final long idLot) {
    dslContext.insertInto(PART, PART.ID_LOT, PART.ID_COLOR, PART.ID_DESIGN, PART.MOLD_ID)
              .values(idLot, idColor, idDesign, moldId)
              .execute();
  }

  /**
   * Makes a lot a set, without kind.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idLot the identifier of the lot.
   */
  private static void insertSet(final DSLContext dslContext, final long idLot) {
    dslContext.insertInto(SET, SET.ID_LOT, SET.NAME).values(idLot, SET_NUMBER + "-1").execute();
  }

  /**
   * Makes a set an official one.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param idLot the identifier of the set.
   */
  private static void insertOfficialSet(final DSLContext dslContext, final long idLot) {
    dslContext.insertInto(OFFICIAL_SET, OFFICIAL_SET.ID_LOT, OFFICIAL_SET.NUMBER).values(idLot, SET_NUMBER).execute();
  }

  /** @return the identifier of a part, committed. */
  private long commitPart() {
    return briventoryDB.produceInTransaction(dslContext -> {
      final long idLot = insertLot(dslContext);
      insertPart(dslContext, idLot);
      return idLot;
    });
  }

  /**
   * Counts the lots of the current test, as the database holds them.
   *
   * @return the number of lots committed.
   */
  private int committedLots() {
    return briventoryDB.produceInConnection(dslContext -> dslContext.fetchCount(LOT, LOT.ID.in(lots)));
  }

  // *******************************************************************************************************************
  // Valid transactions
  // *******************************************************************************************************************

  /** A lot of each kind is accepted: a part, an official set, a MOC, a gear and a minifigure. */
  @Test
  void everyKindCommits() {
    commitPart();
    briventoryDB.consumeInTransaction(dslContext -> {
      final long official = insertLot(dslContext);
      insertSet(dslContext, official);
      insertOfficialSet(dslContext, official);
      final long moc = insertLot(dslContext);
      insertSet(dslContext, moc);
      dslContext.insertInto(MOC, MOC.ID_LOT).values(moc).execute();
      dslContext.insertInto(GEAR, GEAR.ID_LOT).values(insertLot(dslContext)).execute();
      dslContext.insertInto(MINIFIGURE, MINIFIGURE.ID_LOT).values(insertLot(dslContext)).execute();
    });
    assertEquals(lots.size(), committedLots());
  }

  /** A set holding a part and a minifigure made of a part are accepted with positive amounts. */
  @Test
  void contentCommits() {
    final long idPart = commitPart();
    briventoryDB.consumeInTransaction(dslContext -> {
      final long idSet = insertLot(dslContext);
      insertSet(dslContext, idSet);
      insertOfficialSet(dslContext, idSet);
      dslContext.insertInto(SET_LOTS, SET_LOTS.ID_SET, SET_LOTS.ID_LOT, SET_LOTS.AMOUNT)
                .values(idSet, idPart, AMOUNT).execute();
      final long idMinifigure = insertLot(dslContext);
      dslContext.insertInto(MINIFIGURE, MINIFIGURE.ID_LOT).values(idMinifigure).execute();
      dslContext.insertInto(MINIFIGURE_PARTS, MINIFIGURE_PARTS.ID_MINIFIGURE, MINIFIGURE_PARTS.ID_PART,
                            MINIFIGURE_PARTS.AMOUNT)
                .values(idMinifigure, idPart, AMOUNT).execute();
    });
    assertEquals(lots.size(), committedLots());
  }

  // *******************************************************************************************************************
  // Refused transactions
  // *******************************************************************************************************************

  /** A lot without kind is refused. */
  @Test
  void lotWithoutKindRefused() {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, LOT_KIND,
                                 () -> briventoryDB.consumeInTransaction(this::insertLot));
  }

  /** A lot that is both a part and a gear is refused. */
  @Test
  void lotOfTwoKindsRefused() {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, LOT_KIND, () -> briventoryDB.consumeInTransaction(
        dslContext -> {
          final long idLot = insertLot(dslContext);
          insertPart(dslContext, idLot);
          dslContext.insertInto(GEAR, GEAR.ID_LOT).values(idLot).execute();
        }));
  }

  /** A set that is neither official nor a MOC is refused. */
  @Test
  void setWithoutKindRefused() {
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, SET_KIND, () -> briventoryDB.consumeInTransaction(
        dslContext -> insertSet(dslContext, insertLot(dslContext))));
  }

  /** Removing the part of a committed lot is refused: the lot keeps its kind. */
  @Test
  void lastKindDeletionRefused() {
    final long idPart = commitPart();
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, LOT_KIND, () -> briventoryDB.consumeInTransaction(
        dslContext -> dslContext.deleteFrom(PART).where(PART.ID_LOT.eq(idPart)).execute()));
    assertEquals(1, committedLots());
  }

  /** A set holding a zero amount of a lot is refused at once by its check. */
  @Test
  void zeroAmountRefused() {
    final long idPart = commitPart();
    CommitRefusals.assertRefused(CommitRefusals.CHECK_VIOLATION, "check_set_lots_amount",
                                 () -> briventoryDB.consumeInTransaction(dslContext -> {
                                   final long idSet = insertLot(dslContext);
                                   insertSet(dslContext, idSet);
                                   insertOfficialSet(dslContext, idSet);
                                   dslContext.insertInto(SET_LOTS, SET_LOTS.ID_SET, SET_LOTS.ID_LOT, SET_LOTS.AMOUNT)
                                             .values(idSet, idPart, 0).execute();
                                 }));
  }

  // *******************************************************************************************************************
  // Partition of the sets
  // *******************************************************************************************************************

  /**
   * The inheritance test contract of vORM on the partition {@code {official_set, moc}} of {@code set}: a set is a lot,
   * itself of the kind set, written in the transaction of its own kind, and deleted with its lot.
   */
  @Nested
  @DisplayName("Partition of the sets")
  class SetKind implements InheritanceGroupContract {

    /** {@inheritDoc} */
    @Override
    public PersistenceContext persistenceContext() {
      return briventoryDB;
    }

    /** {@inheritDoc} */
    @Override
    public Table<?> parent() {
      return SET;
    }

    /** {@inheritDoc} */
    @Override
    public String trigger() {
      return SET_KIND;
    }

    /** {@inheritDoc} A lot of the kind set. */
    @Override
    public Object insertParent(final DSLContext dslContext) {
      final long idLot = insertLot(dslContext);
      insertSet(dslContext, idLot);
      return idLot;
    }

    /** {@inheritDoc} An official set has the number of the tests. */
    @Override
    public void insertChild(final DSLContext dslContext, final Table<?> child, final Object key) {
      if (child.equals(OFFICIAL_SET)) {
        insertOfficialSet(dslContext, (Long) key);
      } else {
        InheritanceGroupContract.super.insertChild(dslContext, child, key);
      }
    }

    /** {@inheritDoc} The lot of the set, which keeps the partition of the lots. */
    @Override
    public void deleteParent(final DSLContext dslContext, final Object key) {
      dslContext.deleteFrom(LOT).where(LOT.ID.eq((Long) key)).execute();
    }

  }

}
