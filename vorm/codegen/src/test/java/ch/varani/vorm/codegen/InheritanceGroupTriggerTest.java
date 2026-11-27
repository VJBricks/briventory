package ch.varani.vorm.codegen;

import ch.varani.vorm.Constraint;
import ch.varani.vorm.codegen.InheritanceGroupTrigger.Child;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests of {@link InheritanceGroupTrigger}: reading a group from the arguments of one of its triggers, refusing
 * the arguments that {@code trgfunc_check_inheritance_group} would not understand, and merging the triggers of one
 * group. No database is needed.
 */
@DisplayName("InheritanceGroupTrigger")
class InheritanceGroupTriggerTest {

  /** The name of the triggers of the group of the tests. */
  private static final String NAME = "trg_inheritance_group_p_kind";

  /** The arguments of the group of the tests: a partition of p into a and b. */
  private static final List<String> ARGUMENTS = List.of("partition", "p", "id", "a:id_p", "b:id_p");

  /** The arguments are read in their order: constraint, parent, key, children. */
  @Test
  void readsTheArguments() {
    final var group = InheritanceGroupTrigger.of(NAME, ARGUMENTS, true);

    assertThat(group.name()).isEqualTo(NAME);
    assertThat(group.constraint()).isEqualTo(Constraint.PARTITION);
    assertThat(group.parent()).isEqualTo("p");
    assertThat(group.key()).isEqualTo("id");
    assertThat(group.children()).containsExactly(new Child("a", "id_p"), new Child("b", "id_p"));
    assertThat(group.deferred()).isTrue();
  }

  /** The children are copied: changing the list given afterwards changes nothing. */
  @Test
  void childrenAreCopied() {
    final var children = new ArrayList<>(List.of(new Child("a", "id_p")));
    final var group = new InheritanceGroupTrigger(NAME, Constraint.COVERAGE, "p", "id", children, true);

    children.clear();

    assertThat(group.children()).containsExactly(new Child("a", "id_p"));
  }

  /** A trigger without child, or without even a parent, is refused with its name. */
  @Test
  void missingArgumentsAreRefused() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> InheritanceGroupTrigger.of(NAME, List.of("partition", "p", "id"), true))
        .withMessageContaining(NAME);
    assertThatIllegalArgumentException().isThrownBy(() -> InheritanceGroupTrigger.of(NAME, List.of(), true));
  }

  /** A constraint no trigger enforces is refused, as the function of the schema refuses it. */
  @Test
  void unknownConstraintIsRefused() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> InheritanceGroupTrigger.of(NAME, List.of("unconstrained", "p", "id", "a:id_p"), true))
        .withMessageContaining(NAME)
        .withMessageContaining("unconstrained");
  }

  /**
   * A child that is not written {@code table:column} is refused.
   *
   * @param child the malformed child.
   */
  @ParameterizedTest
  @ValueSource(strings = {"a", "a:", ":id_p", "a:id_p:x", ""})
  void malformedChildIsRefused(final String child) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> InheritanceGroupTrigger.of(NAME, List.of("disjunction", "p", "id", child), true))
        .withMessageContaining("'" + child + "'");
  }

  /** The triggers of one group make one group, deferred only if all of them are. */
  @Test
  void mergeKeepsTheDeferralOfAll() {
    final var deferred = InheritanceGroupTrigger.of(NAME, ARGUMENTS, true);
    final var immediate = InheritanceGroupTrigger.of(NAME, ARGUMENTS, false);

    assertThat(deferred.merge(deferred)).isEqualTo(deferred);
    assertThat(deferred.merge(immediate).deferred()).isFalse();
    assertThat(immediate.merge(deferred).deferred()).isFalse();
  }

  /** Two triggers of the same name declaring different groups are refused. */
  @Test
  void mergeOfDifferentGroupsIsRefused() {
    final var group = InheritanceGroupTrigger.of(NAME, ARGUMENTS, true);
    final var other = InheritanceGroupTrigger.of(NAME, List.of("partition", "p", "id", "a:id_p"), true);

    assertThatIllegalArgumentException().isThrownBy(() -> group.merge(other)).withMessageContaining(NAME);
  }

}
