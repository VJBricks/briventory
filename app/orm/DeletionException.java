package orm;

import java.io.Serial;

/**
 * {@code DeletionException} is thrown by a {@link Repository} when the deletion of a model is refused, because its
 * validation for deletion returned at least one error. The deletion is aborted and the surrounding transaction is
 * rolled back.
 */
public final class DeletionException extends RuntimeException {

  @Serial private static final long serialVersionUID = -7691601787934250620L;

  /**
   * Creates a new {@link DeletionException}, whose message names the class of the refused model.
   *
   * @param concerned the class of the model whose deletion has been refused.
   */
  public DeletionException(final Class<?> concerned) {
    super("The validation of " + concerned.getName() + " refused its deletion.");
  }

}
