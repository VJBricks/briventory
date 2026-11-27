package ch.varani.vorm.codegen;

import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code InheritanceGroupTriggers} holds the constrained inheritance groups of a schema, read from the PostgreSQL
 * catalog: the triggers calling {@code trgfunc_check_inheritance_group} on its tables ({@code pg_trigger}), their
 * arguments and their deferral. The triggers of one group (on the parent and on each child) share a name and their
 * arguments, and make one group.
 */
public final class InheritanceGroupTriggers {

  /** The triggers of inheritance groups on the tables of a schema: name, arguments (bytea), deferral. */
  private static final String QUERY = """
      select t.tgname, t.tgargs, t.tgdeferrable and t.tginitdeferred
        from pg_catalog.pg_trigger t
             join pg_catalog.pg_class c on c.oid = t.tgrelid
             join pg_catalog.pg_namespace n on n.oid = c.relnamespace
             join pg_catalog.pg_proc p on p.oid = t.tgfoid
       where p.proname = {0} and n.nspname = {1} and not t.tgisinternal
       order by t.tgname, c.relname""";

  /** The byte separating the arguments of a trigger in {@code pg_trigger.tgargs}, each one ending with it. */
  private static final String ARGUMENT_END = "\0";

  /** The groups, by parent table, sorted by name. */
  private final Map<String, List<InheritanceGroupTrigger>> byParent;

  /**
   * Builds the groups from the triggers read.
   *
   * @param groups the groups read, one per trigger, several for the same group.
   */
  InheritanceGroupTriggers(final List<InheritanceGroupTrigger> groups) {
    final var merged = new LinkedHashMap<List<String>, InheritanceGroupTrigger>();
    groups.forEach(group -> merged.merge(List.of(group.parent(), group.name()), group,
                                         InheritanceGroupTrigger::merge));
    final var parents = new LinkedHashMap<String, List<InheritanceGroupTrigger>>();
    merged.values().stream()
          .sorted(Comparator.comparing(InheritanceGroupTrigger::name))
          .forEach(group -> parents.computeIfAbsent(group.parent(), parent -> new ArrayList<>()).add(group));
    byParent = parents;
  }

  /**
   * Reads the inheritance groups of a schema from the PostgreSQL catalog.
   *
   * @param context the connection of the code generation.
   * @param schema  the name of the schema whose tables carry the triggers.
   * @return the groups of the schema.
   * @throws IllegalArgumentException if a trigger has not the arguments of {@code trgfunc_check_inheritance_group}, or
   *                                  if triggers of the same name declare different groups.
   */
  public static InheritanceGroupTriggers read(final DSLContext context, final String schema) {
    return new InheritanceGroupTriggers(
        context.resultQuery(QUERY, DSL.val(InheritanceGroupTrigger.FUNCTION), DSL.val(schema))
               .fetch(trigger -> InheritanceGroupTrigger.of(trigger.get(0, String.class),
                                                             arguments(trigger.get(1, byte[].class)),
                                                             trigger.get(2, Boolean.class))));
  }

  /**
   * Splits the arguments of a trigger, as {@code pg_trigger.tgargs} holds them: each one followed by a zero byte.
   *
   * @param bytes the arguments of the trigger.
   * @return the arguments.
   */
  static List<String> arguments(final byte[] bytes) {
    return List.of(new String(bytes, StandardCharsets.UTF_8).split(ARGUMENT_END));
  }

  /**
   * Gives the groups of a parent table.
   *
   * @param parent the name of the parent table.
   * @return its constrained groups, sorted by name; empty if it has none.
   */
  public List<InheritanceGroupTrigger> of(final String parent) {
    return byParent.getOrDefault(parent, List.of());
  }

}
