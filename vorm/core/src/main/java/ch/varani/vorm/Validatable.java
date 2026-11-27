package ch.varani.vorm;

import org.jooq.DSLContext;

import java.util.List;

/**
 * {@code Validatable} is an entity that checks its business rules before it is persisted: an
 * {@link EntityRepository} persists it only when {@link #validate(DSLContext)} finds no error, and throws a
 * {@link ValidationException} otherwise.
 *
 * @param <E> the type of the validation errors, chosen by the application.
 */
public interface Validatable<E> {

  /**
   * Checks the business rules of the entity.
   *
   * @param dslContext the {@link DSLContext} of the transaction about to persist the entity, for rules that read the
   *                   database.
   * @return the errors found, empty if the entity is valid.
   */
  List<E> validate(DSLContext dslContext);

}
