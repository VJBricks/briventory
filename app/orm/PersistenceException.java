package orm;

import java.io.Serial;

/**
 * {@code PersistenceException} is thrown by a {@link Repository} when the persistence of a model is refused, because
 * its validation returned at least one error. The persistence is aborted and the surrounding transaction is rolled
 * back.
 */
public final class PersistenceException extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 7118997857840804872L;

  /** The class of the model whose persistence has been refused. */
  private final Class<?> persistableModel;

  /**
   * Creates a new {@link PersistenceException}, without any message nor cause.
   *
   * @param persisableModel the class of the model whose persistence has been refused.
   */
  public PersistenceException(final Class<?> persisableModel) {
    this.persistableModel = persisableModel;
  }

  /** @return the class of the model whose persistence has been refused. */
  public Class<?> getPersistableModel() {
    return persistableModel;
  }

}
