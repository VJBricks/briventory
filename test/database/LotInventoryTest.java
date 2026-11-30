package database;

import jupiter.CommitRefusals;
import jupiter.J5WithApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static jooq.Tables.CONTAINER;
import static jooq.Tables.CONTAINER_TYPE;
import static jooq.Tables.GEAR;
import static jooq.Tables.INVENTORY_TYPE;
import static jooq.Tables.LOCKER;
import static jooq.Tables.LOCKER_SIZE;
import static jooq.Tables.LOT;
import static jooq.Tables.LOT_CONDITION;
import static jooq.Tables.LOT_INVENTORY;
import static jooq.Tables.SELLABLE_LOTS;
import static jooq.Tables.SHARED_CONTAINER;
import static org.jooq.impl.DSL.sum;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests of the stock (database 0.4.0, table {@code lot_inventory}): the amount of a lot, of a condition and
 * a type of inventory, counted in each locker that holds it, always positive, the total being the sum of the lockers.
 * <p>Dependencies: the PostgreSQL database of the shared application ({@link J5WithApplication}), loaded with the
 * schema of {@code conf/database}. The rows are written through {@link BriventoryDB}, in transactions (Invariant 2).
 * Each test writes a shared container of two lockers, a lot (a gear), a condition and a sellable type of inventory of
 * its own, named after a UUID, and deletes them all afterwards.</p>
 */
@DisplayName("Stock of the lots")
class LotInventoryTest extends J5WithApplication {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************
  /** The number of lockers of the container of the tests. */
  private static final short LOCKERS = 2;
  /** The amount of the lot in the first locker. */
  private static final int FIRST_AMOUNT = 200;
  /** The amount of the lot in the second locker. */
  private static final int SECOND_AMOUNT = 50;

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The persistence context, through which every transaction of the tests runs. */
  private BriventoryDB briventoryDB;
  /** The container type of the current test. */
  private long idContainerType;
  /** The locker size of the current test. */
  private long idLockerSize;
  /** The container of the current test. */
  private long idContainer;
  /** The first locker of the container of the current test. */
  private long idFirstLocker;
  /** The second locker of the container of the current test. */
  private long idSecondLocker;
  /** The lot of the current test, a gear. */
  private long idLot;
  /** The condition of the lot of the current test. */
  private long idCondition;
  /** The type of inventory of the current test, sellable. */
  private long idInventoryType;

  // *******************************************************************************************************************
  // Set up & tear down
  // *******************************************************************************************************************

  /** Creates the container, its two lockers, the lot, the condition and the type of inventory of the current test. */
  @BeforeEach
  void setUp() {
    briventoryDB = instanceOf(BriventoryDB.class);
    final String unique = UUID.randomUUID().toString();
    final double length = ThreadLocalRandom.current().nextDouble();
    briventoryDB.consumeInTransaction(dslContext -> {
      idContainerType = dslContext.insertInto(CONTAINER_TYPE, CONTAINER_TYPE.NAME, CONTAINER_TYPE.MIN_LOCKERS,
                                              CONTAINER_TYPE.MAX_LOCKERS)
                                  .values(unique, LOCKERS, LOCKERS).returning(CONTAINER_TYPE.ID).fetchSingle().getId();
      idLockerSize = dslContext.insertInto(LOCKER_SIZE, LOCKER_SIZE.NAME, LOCKER_SIZE.LENGTH, LOCKER_SIZE.WIDTH,
                                           LOCKER_SIZE.HEIGHT)
                               .values(unique, length, length, length).returning(LOCKER_SIZE.ID).fetchSingle().getId();
      idContainer = dslContext.insertInto(CONTAINER, CONTAINER.ID_CONTAINER_TYPE).values(idContainerType)
                              .returning(CONTAINER.ID).fetchSingle().getId();
      dslContext.insertInto(SHARED_CONTAINER, SHARED_CONTAINER.ID_CONTAINER).values(idContainer).execute();
      idFirstLocker = dslContext.insertInto(LOCKER, LOCKER.ID_CONTAINER, LOCKER.ID_LOCKER_SIZE, LOCKER.POSITION)
                                .values(idContainer, idLockerSize, (short) 0).returning(LOCKER.ID).fetchSingle()
                                .getId();
      idSecondLocker = dslContext.insertInto(LOCKER, LOCKER.ID_CONTAINER, LOCKER.ID_LOCKER_SIZE, LOCKER.POSITION)
                                 .values(idContainer, idLockerSize, (short) 1).returning(LOCKER.ID).fetchSingle()
                                 .getId();
      idLot = dslContext.insertInto(LOT).defaultValues().returning(LOT.ID).fetchSingle().getId();
      dslContext.insertInto(GEAR, GEAR.ID_LOT).values(idLot).execute();
      idCondition = dslContext.insertInto(LOT_CONDITION, LOT_CONDITION.NAME, LOT_CONDITION.NEW)
                              .values(unique, true).returning(LOT_CONDITION.ID).fetchSingle().getId();
      idInventoryType = dslContext.insertInto(INVENTORY_TYPE, INVENTORY_TYPE.NAME).values(unique)
                                  .returning(INVENTORY_TYPE.ID).fetchSingle().getId();
      dslContext.insertInto(SELLABLE_LOTS, SELLABLE_LOTS.ID_INVENTORY_TYPE, SELLABLE_LOTS.STOCK)
                .values(idInventoryType, true).execute();
    });
  }

  /** Deletes the stock, the lot, the condition, the type of inventory and the container of the current test. */
  @AfterEach
  void tearDown() {
    briventoryDB.consumeInTransaction(dslContext -> {
      dslContext.deleteFrom(LOT_INVENTORY).where(LOT_INVENTORY.ID_LOT.eq(idLot)).execute();
      dslContext.deleteFrom(LOT).where(LOT.ID.eq(idLot)).execute();
      dslContext.deleteFrom(LOT_CONDITION).where(LOT_CONDITION.ID.eq(idCondition)).execute();
      dslContext.deleteFrom(INVENTORY_TYPE).where(INVENTORY_TYPE.ID.eq(idInventoryType)).execute();
      dslContext.deleteFrom(LOCKER).where(LOCKER.ID_CONTAINER.eq(idContainer)).execute();
      dslContext.deleteFrom(CONTAINER).where(CONTAINER.ID.eq(idContainer)).execute();
      dslContext.deleteFrom(CONTAINER_TYPE).where(CONTAINER_TYPE.ID.eq(idContainerType)).execute();
      dslContext.deleteFrom(LOCKER_SIZE).where(LOCKER_SIZE.ID.eq(idLockerSize)).execute();
    });
  }

  // *******************************************************************************************************************
  // Tests
  // *******************************************************************************************************************

  /** A lot spread over two lockers has a row in each, with its own amount; the total is their sum. */
  @Test
  void lotSpreadOverTwoLockers() {
    briventoryDB.consumeInTransaction(
        dslContext -> dslContext.insertInto(LOT_INVENTORY, LOT_INVENTORY.ID_LOCKER, LOT_INVENTORY.ID_LOT,
                                            LOT_INVENTORY.ID_LOT_CONDITION, LOT_INVENTORY.ID_INVENTORY_TYPE,
                                            LOT_INVENTORY.AMOUNT)
                                .values(idFirstLocker, idLot, idCondition, idInventoryType, FIRST_AMOUNT)
                                .values(idSecondLocker, idLot, idCondition, idInventoryType, SECOND_AMOUNT)
                                .execute());
    final int total = briventoryDB.produceInConnection(
        dslContext -> dslContext.select(sum(LOT_INVENTORY.AMOUNT)).from(LOT_INVENTORY)
                                .where(LOT_INVENTORY.ID_LOT.eq(idLot)).fetchSingle().value1().intValue());
    assertEquals(FIRST_AMOUNT + SECOND_AMOUNT, total);
  }

  /** A zero amount is refused at once by its check. */
  @Test
  void zeroAmountRefused() {
    CommitRefusals.assertRefused(
        CommitRefusals.CHECK_VIOLATION, "check_lot_inventory_amount", () -> briventoryDB.consumeInTransaction(
            dslContext -> dslContext.insertInto(LOT_INVENTORY, LOT_INVENTORY.ID_LOCKER, LOT_INVENTORY.ID_LOT,
                                                LOT_INVENTORY.ID_LOT_CONDITION, LOT_INVENTORY.ID_INVENTORY_TYPE,
                                                LOT_INVENTORY.AMOUNT)
                                    .values(idFirstLocker, idLot, idCondition, idInventoryType, 0)
                                    .execute()));
  }

}
