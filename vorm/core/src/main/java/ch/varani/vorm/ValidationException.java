package ch.varani.vorm;

import java.io.Serial;
import java.util.List;

/**
 * {@code ValidationException} is thrown when an {@link EntityRepository} is asked to persist a {@link Validatable}
 * entity that finds errors in itself: nothing is written.
 */
public final class ValidationException extends RuntimeException {

  /** The version of the serialised form. */
  @Serial
  private static final long serialVersionUID = 4_028_356_179_032_611_045L;

  /** The class of the entity refused. */
  private final Class<?> entity;

  /** The errors found by the entity; not serialised, their type being the application's. */
  private final transient List<Object> errors;

  /**
   * Creates the exception.
   *
   * @param entity the class of the entity refused.
   * @param errors the errors found by the entity, not empty.
   */
  public ValidationException(final Class<?> entity, final List<?> errors) {
    super(entity.getName() + " is not valid: " + errors.size() + " error(s)");
    this.entity = entity;
    this.errors = List.<Object>copyOf(errors);
  }

  /**
   * Gives the class of the entity refused.
   *
   * @return the class of the entity.
   */
  public Class<?> getEntity() {
    return entity;
  }

  /**
   * Gives the errors found by the entity.
   *
   * @return the errors, in the order the entity gave them; empty once the exception has been deserialised.
   */
  public List<Object> getErrors() {
    return errors == null ? List.of() : errors;
  }

}
