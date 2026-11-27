package orm;

import org.jooq.DSLContext;
import org.jooq.Function3;

import java.util.List;
import java.util.function.BiFunction;

/**
 * The {@code RecordLoader} is a {@link orm.LazyLoader} that will handle data that is not represented by a model.
 *
 * @param <K> the key.
 * @param <V> the value.
 *
 * @see orm.DeleteRecordAction
 * @see orm.PersistRecordAction
 */
public final class RecordLoader<K, V> extends LazyLoader<K, V> {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************
  /**
   * Creates a new {@link RecordLoader} for the provided key.
   *
   * @param persistenceContext the {@link PersistenceContext}.
   * @param key the key passed to the fetcher.
   * @param fetcher the function fetching the value of the key.
   * @param actionsCreator the function producing the {@link Action} instances to execute when the value changed.
   */
  RecordLoader(final PersistenceContext persistenceContext,
               final K key,
               final BiFunction<DSLContext, K, V> fetcher,
               final Function3<DSLContext, K, V, List<Action>> actionsCreator) {
    super(persistenceContext, key, fetcher, actionsCreator);
  }

}
