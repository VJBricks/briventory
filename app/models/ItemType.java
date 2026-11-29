package models;

import java.util.Arrays;
import java.util.Optional;

/**
 * The {@code ItemType} enum gives the attributes of each type of item, as BrickLink classifies them: its name, its code
 * at BrickLink, the unit of its dimensions and, for a subtype, its base type. The type itself is the enum
 * {@code item_type} of the database ({@link jooq.enums.ItemType}), which the containers types accept
 * ({@code allowed_item_types}); its attributes are constants of the application, never stored.
 */
public enum ItemType {

  /** A set. */
  SET(jooq.enums.ItemType.set, "Set", 'S', false, null),
  /** A part. */
  PART(jooq.enums.ItemType.part, "Part", 'P', true, null),
  /** A minifigure. */
  MINIFIGURE(jooq.enums.ItemType.minifigure, "Minifigure", 'M', false, null),
  /** A book. */
  BOOK(jooq.enums.ItemType.book, "Book", 'B', false, null),
  /** A gear (clothes, bags, video games...). */
  GEAR(jooq.enums.ItemType.gear, "Gear", 'G', false, null),
  /** A catalog. */
  CATALOG(jooq.enums.ItemType.catalog, "Catalog", 'C', false, null),
  /** The instructions of a set. */
  INSTRUCTION(jooq.enums.ItemType.instruction, "Instruction", 'I', false, null),
  /** The original box of a set. */
  ORIGINAL_BOX(jooq.enums.ItemType.original_box, "Original Box", 'O', false, null),
  /** An unsorted lot. */
  UNSORTED_LOT(jooq.enums.ItemType.unsorted_lot, "Unsorted Lot", 'U', false, null),
  /** A sheet of stickers, a kind of part. */
  STICKERS_SHEET(jooq.enums.ItemType.stickers_sheet, "Stickers Sheet", 'K', false, PART),
  /** An assembly of parts with stickers applied, a kind of part. */
  STICKERED_ASSEMBLY(jooq.enums.ItemType.stickered_assembly, "Stickered Assembly", 'A', true, PART),
  /** An assembly of decorated parts, a kind of part. */
  DECORATED_ASSEMBLY(jooq.enums.ItemType.decorated_assembly, "Decorated Assembly", 'D', true, PART);

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The value of the type in the database. */
  private final jooq.enums.ItemType databaseValue;
  /** The name of the type, in English, as BrickLink names it. */
  private final String label;
  /** The code of the type at BrickLink, unique. */
  private final char code;
  /** {@code true} if the dimensions of an item of this type are given in studs, otherwise in centimetres. */
  private final boolean dimensionInStud;
  /** The type this one is a kind of, {@code null} for a base type. */
  private final ItemType baseType;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a type of item.
   *
   * @param databaseValue the value of the type in the database.
   * @param label the name of the type.
   * @param code the code of the type at BrickLink.
   * @param dimensionInStud {@code true} if the dimensions are given in studs.
   * @param baseType the type this one is a kind of, {@code null} for a base type.
   */
  ItemType(final jooq.enums.ItemType databaseValue, final String label, final char code,
           final boolean dimensionInStud, final ItemType baseType) {
    this.databaseValue = databaseValue;
    this.label = label;
    this.code = code;
    this.dimensionInStud = dimensionInStud;
    this.baseType = baseType;
  }

  // *******************************************************************************************************************
  // Lookups
  // *******************************************************************************************************************

  /**
   * Gives the type of a value of the database.
   *
   * @param databaseValue the value of the database.
   *
   * @return the type, which exists for every value of the enum of the database.
   */
  public static ItemType of(final jooq.enums.ItemType databaseValue) {
    return Arrays.stream(values())
                 .filter(itemType -> itemType.databaseValue == databaseValue)
                 .findFirst()
                 .orElseThrow();
  }

  /**
   * Gives the type of a code of BrickLink.
   *
   * @param code the code, e.g. {@code 'P'} for a part.
   *
   * @return the type, empty for an unknown code.
   */
  public static Optional<ItemType> ofCode(final char code) {
    return Arrays.stream(values()).filter(itemType -> itemType.code == code).findFirst();
  }

  // *******************************************************************************************************************
  // Getters
  // *******************************************************************************************************************

  /** @return the value of the type in the database. */
  public jooq.enums.ItemType getDatabaseValue() {
    return databaseValue;
  }

  /** @return the name of the type, in English, as BrickLink names it. */
  public String getLabel() {
    return label;
  }

  /** @return the code of the type at BrickLink. */
  public char getCode() {
    return code;
  }

  /** @return {@code true} if the dimensions of an item of this type are given in studs, otherwise in centimetres. */
  public boolean isDimensionInStud() {
    return dimensionInStud;
  }

  /** @return the type this one is a kind of, empty for a base type. */
  public Optional<ItemType> getBaseType() {
    return Optional.ofNullable(baseType);
  }

}
