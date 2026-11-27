package orm;

import org.jooq.DSLContext;
import org.jooq.Function3;

import java.util.List;
import java.util.function.BiFunction;

/**
 * {@code ManyModelsLoader} is a {@link LazyLoader} whose value is a {@link List} of {@link Model} instances, typically
 * the children of a one-to-many relationship (for instance the lockers of a container). Instances are created by the
 * {@link Repository}.
 *
 * @param <K> the key used to fetch the models.
 * @param <M> the specific {@link Model}.
 */
public final class ManyModelsLoader<K, M extends Model> extends LazyLoader<K, List<M>> {

  /**
   * Creates a new {@link ManyModelsLoader} for the provided key.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param key the key passed to the fetcher.
   * @param fetcher the function fetching the models of the key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the models changed.
   */
  ManyModelsLoader(final PersistenceContext persistenceContext,
                   final K key,
                   final BiFunction<DSLContext, K, List<M>> fetcher,
                   final Function3<DSLContext, K, List<M>, List<Action>> actionsCreator) {
    super(persistenceContext, key, fetcher, actionsCreator);
  }

}
