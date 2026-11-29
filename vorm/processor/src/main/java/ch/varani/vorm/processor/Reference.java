package ch.varani.vorm.processor;

import javax.lang.model.element.TypeElement;

/**
 * {@code Reference} is the entity that a {@code Ref} or an {@code OptionalRef} refers to, with the repository that
 * loads it: the generated base of a repository receives the repositories of the entities its entities refer to.
 *
 * @param entity     the class of the entity referred to.
 * @param repository the class of its repository.
 * @param table      the generated jOOQ class of its table.
 */
record Reference(TypeElement entity, TypeElement repository, TypeElement table) {
}
