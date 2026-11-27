package orm;

import org.jooq.DSLContext;
import org.jooq.Function3;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * {@code OptionalModelLoader} is a {@link LazyLoader} whose value is an optional {@link Model}: the fetch may find
 * nothing, which is represented by {@link Optional#empty()} (for instance the tokens of an external service, that an
 * account may not have). Instances are created by the {@link Repository}.
 *
 * @param <K> the key used to fetch the model.
 * @param <M> the specific {@link Model}.
 */
public class OptionalModelLoader<K, M extends Model> extends LazyLoader<K, Optional<M>> {

  /**
   * Creates a {@link OptionalModelLoader} without key, for a repository of vORM, which is not a {@link Repository}
   * and cannot call the factory of the repositories of the former ORM.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param fetcher the function fetching the optional model of a key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the optional model
   * changed.
   * @param <K> the type of the key.
   * @param <M> the type of the model.
   *
   * @return the loader.
   */
  public static <K, M extends Model> OptionalModelLoader<K, M> of(
      final PersistenceContext persistenceContext,
      final BiFunction<DSLContext, K, Optional<M>> fetcher,
      final Function3<DSLContext, K, Optional<M>, List<Action>> actionsCreator) {
    return new OptionalModelLoader<>(persistenceContext, fetcher, actionsCreator);
  }

  /**
   * Creates a new {@link OptionalModelLoader} without key: its value is {@code null} until a key is set.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param fetcher the function fetching the optional model of a key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the optional model
   * changed.
   */
  OptionalModelLoader(final PersistenceContext persistenceContext,
                      final BiFunction<DSLContext, K, Optional<M>> fetcher,
                      final Function3<DSLContext, K, Optional<M>, List<Action>> actionsCreator) {
    super(persistenceContext, fetcher, actionsCreator);
  }

  /**
   * Creates a new {@link OptionalModelLoader} for the provided key.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param key the key passed to the fetcher.
   * @param fetcher the function fetching the optional model of the key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the optional model
   * changed.
   */
  OptionalModelLoader(final PersistenceContext persistenceContext,
                      final K key,
                      final BiFunction<DSLContext, K, Optional<M>> fetcher,
                      final Function3<DSLContext, K, Optional<M>, List<Action>> actionsCreator) {
    super(persistenceContext, key, fetcher, actionsCreator);
  }

}
