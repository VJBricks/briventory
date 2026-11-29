package ch.varani.vorm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link OptionalRef}: empty or present, it gives its reference, identifier and entity, compares by
 * reference and writes its foreign key. No dependency.
 */
@DisplayName("OptionalRef")
class OptionalRefTest {

  /** A value of identifier. */
  private static final long VALUE = 3L;

  /** The identifier of the tests. */
  private static final Id<String> ID = Id.of(VALUE);

  /** The empty reference refers to nothing. */
  @Test
  @DisplayName("refers to nothing when empty")
  void empty() {
    final OptionalRef<String> empty = OptionalRef.empty();

    assertThat(empty.isPresent()).isFalse();
    assertThat(empty.ref()).isEmpty();
    assertThat(empty.id()).isEmpty();
    assertThat(empty.get()).isEmpty();
    assertThat(empty).hasToString("OptionalRef.empty");
  }

  /** A present reference gives its reference, its identifier and its entity. */
  @Test
  @DisplayName("gives its reference when present")
  void present() {
    final OptionalRef<String> present = OptionalRef.of(Ref.to(ID, "three"));

    assertThat(present.isPresent()).isTrue();
    assertThat(present.ref()).contains(Ref.of(ID));
    assertThat(present.id()).contains(ID);
    assertThat(present.get()).contains("three");
    assertThat(present).hasToString("OptionalRef(3)");
  }

  /** Two optional references are equal when they hold the same reference, or are both empty. */
  @Test
  @DisplayName("compares by reference")
  void comparesByReference() {
    assertThat(OptionalRef.of(Ref.of(ID))).isEqualTo(OptionalRef.of(Ref.to(ID, "three")))
                                          .hasSameHashCodeAs(OptionalRef.of(Ref.of(ID)))
                                          .isNotEqualTo(OptionalRef.empty()).isNotEqualTo(Ref.of(ID));
    assertThat(OptionalRef.<String>empty()).isEqualTo(OptionalRef.<Integer>empty());
  }

  /** The foreign key is the value of the identifier, {@code null} when empty or missing. */
  @Test
  @DisplayName("writes its foreign key")
  void writesItsForeignKey() {
    assertThat(OptionalRef.valueOf(OptionalRef.of(Ref.of(ID)))).isEqualTo(VALUE);
    assertThat(OptionalRef.valueOf(OptionalRef.empty())).isNull();
    assertThat(OptionalRef.valueOf(null)).isNull();
  }

}
