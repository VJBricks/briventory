package ch.varani.vorm.processor;

import java.util.Set;

import javax.lang.model.element.TypeElement;

/**
 * {@code GroupSchema} is an inheritance group of a parent table, as {@code @SchemaInheritanceGroup} describes it on
 * the generated jOOQ class of the parent.
 *
 * @param trigger    the name of the constraint trigger enforcing the group, empty for an unconstrained group.
 * @param constraint the name of the constraint of the group ({@code PARTITION}, {@code DISJUNCTION}…).
 * @param children   the generated jOOQ classes of the child tables of the group.
 * @param deferred   whether the trigger is {@code DEFERRABLE INITIALLY DEFERRED}.
 */
record GroupSchema(String trigger, String constraint, Set<TypeElement> children, boolean deferred) {
}
