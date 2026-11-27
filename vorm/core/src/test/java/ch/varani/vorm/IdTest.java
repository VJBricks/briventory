package ch.varani.vorm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link Id}: an identifier holds its value, compares by value and is written as its decimal value. No
 * dependency.
 */
@DisplayName("Id")
class IdTest {

  /** A value of identifier. */
  private static final long VALUE = 42L;

  /** An identifier gives back the value it was created with. */
  @Test
  @DisplayName("holds its value")
  void holdsItsValue() {
    assertThat(Id.<String>of(VALUE).value()).isEqualTo(VALUE);
  }

  /** Two identifiers of the same value are equal, and have the same hash code. */
  @Test
  @DisplayName("compares by value")
  void comparesByValue() {
    assertThat(Id.<String>of(VALUE)).isEqualTo(new Id<String>(VALUE)).hasSameHashCodeAs(new Id<String>(VALUE));
    assertThat(Id.<String>of(VALUE)).isNotEqualTo(Id.<String>of(VALUE + 1));
  }

  /** The value of a missing identifier is {@code null}, the one of an identifier its value. */
  @Test
  @DisplayName("gives the value of an identifier that may be missing")
  void valueOf() {
    assertThat(Id.valueOf(null)).isNull();
    assertThat(Id.valueOf(Id.of(VALUE))).isEqualTo(VALUE);
  }

  /** An identifier is written as its decimal value, as in a URL or a form. */
  @Test
  @DisplayName("is written as its value")
  void isWrittenAsItsValue() {
    assertThat(Id.of(VALUE)).hasToString("42");
  }

}
