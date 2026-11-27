package ch.varani.vorm;

import java.util.Arrays;
import java.util.Optional;

/**
 * {@code Constraint} is the constraint of an <em>inheritance group</em>: the number of children of the group that a
 * row of the parent table may have. A child table is a sub-population of its parent (its primary key is a foreign key
 * to the primary key of the parent); the children of a parent are organised in groups, each with one constraint.
 *
 * <p>The schema is the source of truth of these constraints: every constrained group is enforced by deferred
 * constraint triggers calling the function {@code trgfunc_check_inheritance_group} of the schema {@code public}, whose
 * first argument is the {@link #triggerArgument() trigger argument} of the constraint. An unconstrained group has no
 * trigger.
 */
public enum Constraint {

  /** Any number of children (0..n); no trigger. */
  UNCONSTRAINED(null, 0, Integer.MAX_VALUE),

  /** At least one child (1..n). */
  COVERAGE("coverage", 1, Integer.MAX_VALUE),

  /** At most one child (0..1). */
  DISJUNCTION("disjunction", 0, 1),

  /** Exactly one child. */
  PARTITION("partition", 1, 1);

  /** The first argument of the triggers enforcing this constraint; {@code null} when no trigger enforces it. */
  private final String argument;

  /** The smallest number of children a parent row may have. */
  private final int minimum;

  /** The largest number of children a parent row may have ({@link Integer#MAX_VALUE} for no limit). */
  private final int maximum;

  /**
   * Creates a constraint.
   *
   * @param argument the first argument of the triggers enforcing it, {@code null} when none does.
   * @param minimum  the smallest number of children of a parent row.
   * @param maximum  the largest number of children of a parent row.
   */
  Constraint(final String argument, final int minimum, final int maximum) {
    this.argument = argument;
    this.minimum = minimum;
    this.maximum = maximum;
  }

  /**
   * Gives the constraint named by the first argument of an inheritance group trigger.
   *
   * @param argument the first argument of a trigger calling {@code trgfunc_check_inheritance_group}.
   * @return the constraint it names.
   * @throws IllegalArgumentException if no constraint is enforced under this name ({@code UNCONSTRAINED} included,
   *                                  which no trigger enforces).
   */
  public static Constraint ofTriggerArgument(final String argument) {
    return Arrays.stream(values())
                 .filter(constraint -> constraint.triggerArgument().filter(argument::equals).isPresent())
                 .findFirst()
                 .orElseThrow(() -> new IllegalArgumentException(
                     "No inheritance group constraint is enforced as '" + argument + "'"));
  }

  /**
   * Gives the first argument of the triggers enforcing this constraint.
   *
   * @return the argument, or nothing for {@link #UNCONSTRAINED}, which no trigger enforces.
   */
  public Optional<String> triggerArgument() {
    return Optional.ofNullable(argument);
  }

  /**
   * Tells whether a parent row may have the given number of children of the group.
   *
   * @param children the number of children of the group of a parent row, never negative.
   * @return {@code true} if this constraint admits that number.
   */
  public boolean admits(final int children) {
    return children >= minimum && children <= maximum;
  }

}
