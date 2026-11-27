package orm;

import org.jooq.DSLContext;
import org.jooq.Function3;

import java.util.List;
import java.util.function.BiFunction;

/**
 * {@code ModelLoader} is a {@link LazyLoader} whose value is a single, mandatory {@link Model} (for instance the type
 * of a container). Instances are created by the {@link Repository}.
 *
 * @param <K> the key used to fetch the model.
 * @param <M> the specific {@link Model}.
 */
public final class ModelLoader<K, M extends Model> extends LazyLoader<K, M> {

  /**
   * Creates a {@link ModelLoader} without key, for a repository of vORM, which is not a {@link Repository} and cannot
   * call the factory of the repositories of the former ORM.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param fetcher the function fetching the model of a key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the model
   * changed.
   * @param <K> the type of the key.
   * @param <M> the type of the model.
   *
   * @return the loader.
   */
  public static <K, M extends Model> ModelLoader<K, M> of(
      final PersistenceContext persistenceContext,
      final BiFunction<DSLContext, K, M> fetcher,
      final Function3<DSLContext, K, M, List<Action>> actionsCreator) {
    return new ModelLoader<>(persistenceContext, fetcher, actionsCreator);
  }


  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************
  /**
   * Creates a new {@link ModelLoader} without key: its value is {@code null} until a key is set.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param fetcher the function fetching the model of a key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the model changed.
   */
  ModelLoader(final PersistenceContext persistenceContext,
              final BiFunction<DSLContext, K, M> fetcher,
              final Function3<DSLContext, K, M, List<Action>> actionsCreator
  ) {
    super(persistenceContext, fetcher, actionsCreator);
  }

  /**
   * Creates a new {@link ModelLoader} for the provided key.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param key the key passed to the fetcher.
   * @param fetcher the function fetching the model of the key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the model changed.
   */
  ModelLoader(final PersistenceContext persistenceContext,
              final K key,
              final BiFunction<DSLContext, K, M> fetcher,
              final Function3<DSLContext, K, M, List<Action>> actionsCreator) {
    super(persistenceContext, key, fetcher, actionsCreator);
  }

}
