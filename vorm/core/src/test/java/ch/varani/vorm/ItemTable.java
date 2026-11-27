package ch.varani.vorm;

import org.jooq.Identity;
import org.jooq.TableField;
import org.jooq.UniqueKey;
import org.jooq.impl.DSL;
import org.jooq.impl.Internal;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jooq.impl.UpdatableRecordImpl;

import java.io.Serial;
import java.util.UUID;

/**
 * {@code ItemTable} is the jOOQ table {@code item} of the tests of {@link EntityRepository}, written as jOOQ would
 * generate it: an identity {@code id}, a {@code name} and a {@code note} with a default value. Its schema is the one
 * the test creates, of a name drawn once per run.
 */
final class ItemTable extends TableImpl<ItemTable.ItemRecord> {

  /** The version of the serialised form. */
  @Serial
  private static final long serialVersionUID = 1L;

  /** The schema of the table, created and dropped by the test. */
  static final String SCHEMA = "vorm_core_" + UUID.randomUUID().toString().replace("-", "");

  /** The table, of which jOOQ builds the records with their constructor without parameter. */
  static final ItemTable ITEM = new ItemTable();

  /** The identity, primary key (declared by {@link #getIdentity()}). */
  private final TableField<ItemRecord, Long> id = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false));

  /** The name, not null. */
  private final TableField<ItemRecord, String> name = createField(DSL.name("name"), SQLDataType.CLOB.nullable(false));

  /** The note, not null with a default value. */
  private final TableField<ItemRecord, String> note = createField(DSL.name("note"), SQLDataType.CLOB.nullable(false));

  /** Creates the table, in the schema of the test. */
  private ItemTable() {
    super(DSL.name(SCHEMA, "item"));
  }

  /**
   * Gives the column {@code id}.
   *
   * @return the field of the column.
   */
  TableField<ItemRecord, Long> idField() {
    return id;
  }

  /**
   * Gives the column {@code name}.
   *
   * @return the field of the column.
   */
  TableField<ItemRecord, String> nameField() {
    return name;
  }

  /**
   * Gives the column {@code note}.
   *
   * @return the field of the column.
   */
  TableField<ItemRecord, String> noteField() {
    return note;
  }

  /** {@inheritDoc} */
  @Override
  public Class<ItemRecord> getRecordType() {
    return ItemRecord.class;
  }

  /** {@inheritDoc} */
  @Override
  public Identity<ItemRecord, Long> getIdentity() {
    return Internal.createIdentity(this, id);
  }

  /** {@inheritDoc} */
  @Override
  public UniqueKey<ItemRecord> getPrimaryKey() {
    return Internal.createUniqueKey(this, DSL.name("pk_item"), id);
  }

  /** {@code ItemRecord} is a record of {@link ItemTable}. */
  static final class ItemRecord extends UpdatableRecordImpl<ItemRecord> {

    /** The version of the serialised form. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** Creates a record of the table, as jOOQ does (through {@link org.jooq.DSLContext#newRecord}). */
    ItemRecord() {
      super(ITEM);
    }

  }

}
