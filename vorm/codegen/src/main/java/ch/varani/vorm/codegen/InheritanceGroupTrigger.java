package ch.varani.vorm.codegen;

import ch.varani.vorm.Constraint;

import java.util.List;

/**
 * {@code InheritanceGroupTrigger} is a constrained inheritance group as its triggers declare it: the arguments given to
 * {@code trgfunc_check_inheritance_group} — the constraint, the parent table, its key column, and the children as
 * {@code table:column} — under the name shared by the triggers of the group.
 *
 * @param name        the name of the triggers of the group.
 * @param constraint  the constraint of the group.
 * @param parent      the name of the parent table.
 * @param key         the key column of the parent table.
 * @param children    the children of the group, in the order of the arguments.
 * @param deferred    whether every trigger of the group read so far is {@code DEFERRABLE INITIALLY DEFERRED}.
 */
public record InheritanceGroupTrigger(String name,
                                      Constraint constraint,
                                      String parent,
                                      String key,
                                      List<Child> children,
                                      boolean deferred) {

  /** The name of the function called by the triggers of inheritance groups. */
  public static final String FUNCTION = "trgfunc_check_inheritance_group";

  /** The number of arguments before the children: the constraint, the parent table and its key. */
  private static final int HEADER = 3;

  /** The separator of the table and the column of a child, in the arguments. */
  private static final String SEPARATOR = ":";

  /**
   * A child table of a group, and its foreign key column to the key of the parent.
   *
   * @param table  the name of the child table.
   * @param column the name of its column referencing the key of the parent.
   */
  public record Child(String table, String column) { }

  /**
   * Creates a group; the list of the children is copied.
   *
   * @param name       the name of the triggers of the group.
   * @param constraint the constraint of the group.
   * @param parent     the name of the parent table.
   * @param key        the key column of the parent table.
   * @param children   the children of the group.
   * @param deferred   whether every trigger of the group is deferred.
   */
  public InheritanceGroupTrigger {
    children = List.copyOf(children);
  }

  /**
   * Reads a group from one of its triggers.
   *
   * @param name      the name of the trigger.
   * @param arguments the arguments of the trigger.
   * @param deferred  whether the trigger is {@code DEFERRABLE INITIALLY DEFERRED}.
   * @return the group the trigger declares.
   * @throws IllegalArgumentException if the arguments are not those of {@code trgfunc_check_inheritance_group}: a
   *                                  constraint, a parent table, its key and at least one child {@code table:column}.
   */
  public static InheritanceGroupTrigger of(final String name, final List<String> arguments, final boolean deferred) {
    if (arguments.size() <= HEADER) {
      throw invalid(name, "expects a constraint, a parent table, its key and at least one child, got " + arguments);
    }
    final Constraint constraint;
    try {
      constraint = Constraint.ofTriggerArgument(arguments.get(0));
    } catch (final IllegalArgumentException e) {
      throw invalid(name, e.getMessage());
    }
    final var children = arguments.subList(HEADER, arguments.size()).stream().map(child -> {
      final var parts = child.split(SEPARATOR, -1);
      if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
        throw invalid(name, "a child is written table:column, got '" + child + "'");
      }
      return new Child(parts[0], parts[1]);
    }).toList();
    return new InheritanceGroupTrigger(name, constraint, arguments.get(1), arguments.get(2), children, deferred);
  }

  /**
   * Merges this group with the same group read from another of its triggers: the group is deferred only if all its
   * triggers are.
   *
   * @param other the group read from another trigger of the same name and parent.
   * @return the merged group.
   * @throws IllegalArgumentException if the other trigger declares a different group under the same name.
   */
  public InheritanceGroupTrigger merge(final InheritanceGroupTrigger other) {
    if (!withDeferred(true).equals(other.withDeferred(true))) {
      throw invalid(name, "its triggers declare different groups: " + this + " and " + other);
    }
    return withDeferred(deferred && other.deferred);
  }

  /**
   * Gives this group with another deferral.
   *
   * @param isDeferred whether every trigger of the group is deferred.
   * @return the same group, with this deferral.
   */
  private InheritanceGroupTrigger withDeferred(final boolean isDeferred) {
    return new InheritanceGroupTrigger(name, constraint, parent, key, children, isDeferred);
  }

  /**
   * Builds the exception of an invalid trigger.
   *
   * @param name   the name of the trigger.
   * @param reason why it is invalid.
   * @return the exception, naming the trigger.
   */
  private static IllegalArgumentException invalid(final String name, final String reason) {
    return new IllegalArgumentException("Inheritance group trigger " + name + ": " + reason);
  }

}
