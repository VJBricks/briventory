package orm;

import java.io.Serial;

/**
 * {@code RepositoryException} is an unchecked exception reporting a failure of a {@link Repository} that is not a
 * validation failure (see {@link PersistenceException} and {@link DeletionException} for those).
 */
public class RepositoryException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1912339798092539638L;

  /**
   * Creates a new {@link RepositoryException}.
   *
   * @param message the detail message.
   */
  public RepositoryException(final String message) {
    super(message);
  }

  /**
   * Creates a new {@link RepositoryException}, wrapping the original failure.
   *
   * @param message the detail message.
   * @param cause the original failure.
   */
  public RepositoryException(final String message, final Throwable cause) {
    super(message, cause);
  }

}
