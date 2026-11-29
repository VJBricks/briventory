package ch.varani.vorm.processor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link Names}: the constants of the attributes, the capitalised names of the accessors, and the
 * suggestions given for a name matching nothing. No dependency.
 */
@DisplayName("Names")
class NamesTest {

  /** The distance between {@code KITTEN} and {@code SITTING}: two replacements and an insertion. */
  private static final int KITTEN_TO_SITTING = 3;

  /** The constant of an attribute is its camelCase in upper snake_case. */
  @Test
  @DisplayName("writes the constant of an attribute")
  void constant() {
    assertThat(Names.constant("id")).isEqualTo("ID");
    assertThat(Names.constant("idContainerType")).isEqualTo("ID_CONTAINER_TYPE");
    assertThat(Names.constant("URL")).isEqualTo("U_R_L");
  }

  /** The name following {@code get}, {@code is} or {@code set} starts with an upper case letter. */
  @Test
  @DisplayName("capitalises a name")
  void capitalize() {
    assertThat(Names.capitalize("minLockers")).isEqualTo("MinLockers");
  }

  /** The name of a parameter of a type starts with a lower case letter. */
  @Test
  @DisplayName("decapitalises a name")
  void decapitalize() {
    assertThat(Names.decapitalize("WidgetsRepository")).isEqualTo("widgetsRepository");
  }

  /** The edit distance counts the insertions, deletions and replacements. */
  @Test
  @DisplayName("measures the distance between two names")
  void distance() {
    assertThat(Names.distance("NAME", "NAME")).isZero();
    assertThat(Names.distance("NME", "NAME")).isEqualTo(1);
    assertThat(Names.distance("", "ID")).isEqualTo(2);
    assertThat(Names.distance("KITTEN", "SITTING")).isEqualTo(KITTEN_TO_SITTING);
  }

  /**
   * The closest candidate is suggested when it is close enough; between candidates as close, the first in
   * alphabetical order.
   */
  @Test
  @DisplayName("suggests the closest name")
  void closest() {
    assertThat(Names.closest("ID_CONTAINER_TYP", List.of("ID", "ID_CONTAINER_TYPE"))).contains("ID_CONTAINER_TYPE");
    assertThat(Names.closest("NAM", List.of("NAMES", "NAME", "NAMED"))).contains("NAME");
    assertThat(Names.closest("AB", List.of("XY", "AX"))).contains("AX");
    assertThat(Names.closest("CD", List.of("XB", "XA"))).contains("XA");
    assertThat(Names.closest("SOMETHING_ELSE", List.of("ID", "NAME"))).isEmpty();
  }

}
