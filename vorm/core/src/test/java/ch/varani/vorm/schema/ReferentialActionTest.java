package ch.varani.vorm.schema;

import org.jooq.impl.QOM.ForeignKeyRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link ReferentialAction}: the generator of vORM maps the foreign key rules of jOOQ by their names,
 * which therefore match one to one. Neither a database nor an application is needed.
 */
@DisplayName("ReferentialAction")
class ReferentialActionTest {

  /** Every rule of jOOQ has the action of the same name, and every action a rule. */
  @Test
  void sameNamesAsTheRulesOfJooq() {
    final var rules = Arrays.stream(ForeignKeyRule.values()).map(Enum::name);
    final var actions = Arrays.stream(ReferentialAction.values()).map(Enum::name);

    assertThat(rules).containsExactlyInAnyOrderElementsOf(actions.toList());
    assertThat(ReferentialAction.valueOf(ForeignKeyRule.CASCADE.name())).isEqualTo(ReferentialAction.CASCADE);
  }

}
