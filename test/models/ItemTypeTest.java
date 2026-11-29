package models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of the enums of the application that replaced constant tables of the database: {@link ItemType}, the
 * attributes of the enum {@code item_type} of the database, and {@link Dimension}, the former table
 * {@code constants}. No database is needed: the enum of the database is the generated {@link jooq.enums.ItemType}.
 */
@DisplayName("Types of items and dimensions")
class ItemTypeTest {

  /** The tolerance of the comparisons of lengths, in millimetres. */
  private static final double DELTA = 1e-9;
  /** A number of studs. */
  private static final double FOUR_STUDS = 4;
  /** The length of four studs, in millimetres. */
  private static final double FOUR_STUDS_MM = 32.0;
  /** The length of a centimetre, in millimetres. */
  private static final double CENTIMETRE_MM = 10.0;
  /** The height of a stud, in millimetres. */
  private static final double STUD_HEIGHT_MM = 1.7;

  /** Every value of the enum of the database has exactly one type of the application, and back. */
  @Test
  @DisplayName("Every value of the database has its type")
  void everyDatabaseValueHasItsType() {
    for (final jooq.enums.ItemType databaseValue : jooq.enums.ItemType.values()) {
      assertEquals(databaseValue, ItemType.of(databaseValue).getDatabaseValue());
    }
    assertEquals(jooq.enums.ItemType.values().length, ItemType.values().length);
  }

  /** The codes of BrickLink are unique, and each one gives its type back; an unknown code gives none. */
  @Test
  @DisplayName("Codes are unique and found")
  void codesAreUnique() {
    final Set<Character> codes = Arrays.stream(ItemType.values()).map(ItemType::getCode).collect(Collectors.toSet());
    assertEquals(ItemType.values().length, codes.size());
    for (final ItemType itemType : ItemType.values()) {
      assertEquals(Optional.of(itemType), ItemType.ofCode(itemType.getCode()));
    }
    assertEquals(Optional.empty(), ItemType.ofCode('Z'));
  }

  /** The attributes of the former table {@code item_type} are kept: name, unit and base type. */
  @Test
  @DisplayName("Attributes of the types")
  void attributes() {
    assertEquals("Original Box", ItemType.ORIGINAL_BOX.getLabel());
    assertTrue(ItemType.PART.isDimensionInStud());
    assertFalse(ItemType.SET.isDimensionInStud());
    assertEquals(Optional.empty(), ItemType.PART.getBaseType());
    assertEquals(Optional.of(ItemType.PART), ItemType.STICKERED_ASSEMBLY.getBaseType());
  }

  /** The dimensions convert to millimetres with the values of the former table {@code constants}. */
  @Test
  @DisplayName("Dimensions in millimetres")
  void dimensions() {
    assertEquals(FOUR_STUDS_MM, Dimension.STUD.toMillimetres(FOUR_STUDS), DELTA);
    assertEquals(CENTIMETRE_MM, Dimension.CENTIMETRE.getMillimetres(), DELTA);
    assertEquals(STUD_HEIGHT_MM, Dimension.STUD_HEIGHT.getMillimetres(), DELTA);
  }

}
