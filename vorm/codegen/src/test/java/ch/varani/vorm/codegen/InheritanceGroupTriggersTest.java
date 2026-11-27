package ch.varani.vorm.codegen;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests of {@link InheritanceGroupTriggers}: the arguments of a trigger as the catalog stores them, and the
 * grouping of the triggers by parent and name. Reading the catalog itself is tested by {@link VormGeneratorTest},
 * against PostgreSQL.
 */
@DisplayName("InheritanceGroupTriggers")
class InheritanceGroupTriggersTest {

  /**
   * Builds the group of one trigger.
   *
   * @param name     the name of the trigger.
   * @param parent   the parent table.
   * @param child    the only child table.
   * @param deferred whether the trigger is deferred.
   * @return the group.
   */
  private static InheritanceGroupTrigger trigger(final String name, final String parent, final String child,
                                                 final boolean deferred) {
    return InheritanceGroupTrigger.of(name, List.of("coverage", parent, "id", child + ":id_" + parent), deferred);
  }

  /** {@code pg_trigger.tgargs} ends every argument with a zero byte; non-ASCII names are decoded as UTF-8. */
  @Test
  void argumentsAreSplitAtZeroBytes() {
    final var bytes = "partition\0p\0id\0é:id_p\0".getBytes(StandardCharsets.UTF_8);

    assertThat(InheritanceGroupTriggers.arguments(bytes)).containsExactly("partition", "p", "id", "é:id_p");
  }

  /** The triggers of one group are merged; the groups of a parent are sorted by name; another parent has none. */
  @Test
  void groupsByParentAndName() {
    final var groups = new InheritanceGroupTriggers(List.of(trigger("trg_z", "p", "a", true),
                                                            trigger("trg_a", "p", "b", true),
                                                            trigger("trg_z", "p", "a", false),
                                                            trigger("trg_q", "q", "c", true)));

    assertThat(groups.of("p")).extracting(InheritanceGroupTrigger::name).containsExactly("trg_a", "trg_z");
    assertThat(groups.of("p").get(1).deferred()).isFalse();
    assertThat(groups.of("q")).hasSize(1);
    assertThat(groups.of("r")).isEmpty();
  }

  /** Triggers of the same name and parent declaring different groups are refused. */
  @Test
  void conflictingTriggersAreRefused() {
    final var triggers = List.of(trigger("trg_z", "p", "a", true), trigger("trg_z", "p", "b", true));

    assertThatIllegalArgumentException().isThrownBy(() -> new InheritanceGroupTriggers(triggers));
  }

}
