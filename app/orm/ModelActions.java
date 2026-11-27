package orm;

import org.jooq.DSLContext;

import java.util.List;

/**
 * {@code ModelActions} gathers static helpers producing the {@link Action} instances to execute when a model is
 * persisted.
 */
public final class ModelActions {

  /** Hides the constructor of this utility class. */
  private ModelActions() { /* Utility class. */ }

  /**
   * Returns the actions produced by the provided {@link LazyLoader}, depending on its key and on its value (for
   * instance the persistence of a value that has been modified). A loader that has never been fetched has nothing to
   * persist.
   *
   * @param dslContext the {@link DSLContext}.
   * @param lazyLoader the {@link LazyLoader} whose actions are requested.
   * @param <K> the type of the key of the loader.
   * @param <V> the type of the value of the loader.
   *
   * @return the {@link List} of {@link Action} instances to execute, possibly empty.
   */
  public static <K, V> List<Action> fromLazyLoader(final DSLContext dslContext,
                                                   final LazyLoader<K, V> lazyLoader) {
    return lazyLoader.createActions(dslContext);
  }

}
