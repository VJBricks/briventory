package ch.varani.vorm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of {@link Ref}: a reference keeps its identifier, gives the entity it was built with, loads it once
 * through its finder, refuses to load without one, compares by identifier and writes its foreign key. No dependency:
 * the finders are lambdas.
 */
@DisplayName("Ref")
class RefTest {

  /** A value of identifier. */
  private static final long VALUE = 7L;

  /** The identifier of the tests. */
  private static final Id<String> ID = Id.of(VALUE);

  /** A reference built from its entity gives it without any finder. */
  @Test
  @DisplayName("gives the entity it was built with")
  void givesItsEntity() {
    final Ref<String> ref = Ref.to(ID, "seven");

    assertThat(ref.isLoaded()).isTrue();
    assertThat(ref.get()).isEqualTo("seven");
    assertThat(ref.id()).isEqualTo(ID);
  }

  /** A lazy reference loads its entity on the first call only. */
  @Test
  @DisplayName("loads its entity once")
  void loadsOnce() {
    final List<Id<String>> loads = new ArrayList<>();
    final Ref<String> ref = Ref.lazy(ID, id -> {
      loads.add(id);
      return Optional.of("loaded " + id);
    });

    assertThat(ref.isLoaded()).isFalse();
    assertThat(ref.get()).isEqualTo("loaded 7");
    assertThat(ref.get()).isEqualTo("loaded 7");
    assertThat(loads).containsExactly(ID);
    assertThat(ref.isLoaded()).isTrue();
  }

  /** A lazy reference whose entity does not exist fails: the foreign key should have prevented it. */
  @Test
  @DisplayName("fails when its entity does not exist")
  void failsWithoutEntity() {
    final Ref<String> ref = Ref.lazy(ID, id -> Optional.empty());

    assertThatThrownBy(ref::get).isInstanceOf(IllegalStateException.class)
                                .hasMessage("no entity has the identifier 7, which a foreign key refers to");
  }

  /** A reference built from its identifier alone cannot load its entity. */
  @Test
  @DisplayName("cannot load from an identifier alone")
  void cannotLoadDetached() {
    final Ref<String> ref = Ref.of(ID);

    assertThat(ref.isLoaded()).isFalse();
    assertThatThrownBy(ref::get).isInstanceOf(IllegalStateException.class)
                                .hasMessage("the entity 7 is not loaded: a reference built from its identifier "
                                            + "cannot load it");
  }

  /** Two references to the same identifier are equal, loaded or not; the reference is described by its identifier. */
  @Test
  @DisplayName("compares by identifier")
  void comparesByIdentifier() {
    assertThat(Ref.of(ID)).isEqualTo(Ref.to(ID, "seven")).hasSameHashCodeAs(Ref.to(ID, "seven"))
                          .isNotEqualTo(Ref.of(Id.of(VALUE + 1))).isNotEqualTo(ID).hasToString("Ref(7)");
  }

  /** The foreign key of a reference is the value of its identifier, {@code null} without reference. */
  @Test
  @DisplayName("writes its foreign key")
  void writesItsForeignKey() {
    assertThat(Ref.valueOf(Ref.of(ID))).isEqualTo(VALUE);
    assertThat(Ref.valueOf(null)).isNull();
  }

}
