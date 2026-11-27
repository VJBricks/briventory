package ch.varani.vorm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests of {@link Constraint}: the cardinality each constraint admits, and its correspondence with the first
 * argument of the triggers calling {@code trgfunc_check_inheritance_group} (database 0.2.0). Neither a database nor
 * an application is needed.
 */
@DisplayName("Constraint")
class ConstraintTest {

  /** A number of children larger than any group of the schema. */
  private static final int MANY = 1_000;

  /**
   * Every constraint admits exactly its range of children: 0..n, 1..n, 0..1 and 1.
   *
   * @param constraint the constraint under test.
   * @param none       whether it admits no child.
   * @param one        whether it admits one child.
   * @param two        whether it admits two children.
   */
  @ParameterizedTest
  @CsvSource({"UNCONSTRAINED, true, true, true",
              "COVERAGE, false, true, true",
              "DISJUNCTION, true, true, false",
              "PARTITION, false, true, false"})
  void admitsItsCardinality(final Constraint constraint, final boolean none, final boolean one, final boolean two) {
    assertThat(constraint.admits(0)).isEqualTo(none);
    assertThat(constraint.admits(1)).isEqualTo(one);
    assertThat(constraint.admits(2)).isEqualTo(two);
  }

  /** The constraints without upper bound admit any number of children; a negative number is never admitted. */
  @Test
  void boundsOfTheRange() {
    assertThat(Constraint.UNCONSTRAINED.admits(MANY)).isTrue();
    assertThat(Constraint.COVERAGE.admits(Integer.MAX_VALUE)).isTrue();
    assertThat(Constraint.UNCONSTRAINED.admits(-1)).isFalse();
  }

  /**
   * Every constraint enforced by a trigger is found back from its argument, the one the schema writes.
   *
   * @param argument the first argument of an inheritance group trigger.
   */
  @ParameterizedTest
  @ValueSource(strings = {"coverage", "disjunction", "partition"})
  void roundTripOfTheTriggerArgument(final String argument) {
    final var constraint = Constraint.ofTriggerArgument(argument);

    assertThat(constraint.triggerArgument()).contains(argument);
  }

  /** An unconstrained group has no trigger: no argument, and its name is not an argument either. */
  @Test
  void unconstrainedHasNoTrigger() {
    assertThat(Constraint.UNCONSTRAINED.triggerArgument()).isEqualTo(Optional.empty());
    assertThatIllegalArgumentException().isThrownBy(() -> Constraint.ofTriggerArgument("unconstrained"));
  }

  /**
   * An argument the trigger function would refuse is refused too, with a message naming it; the match is exact.
   *
   * @param argument an argument naming no enforced constraint.
   */
  @ParameterizedTest
  @ValueSource(strings = {"", "PARTITION", "partitions", "exclusion"})
  void unknownArgumentIsRefused(final String argument) {
    assertThatIllegalArgumentException().isThrownBy(() -> Constraint.ofTriggerArgument(argument))
                                        .withMessageContaining("'" + argument + "'");
  }

}
