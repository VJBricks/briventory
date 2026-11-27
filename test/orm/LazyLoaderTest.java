package orm;

import org.jooq.DSLContext;
import org.jooq.Function3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link LazyLoader}, through a minimal concrete subclass: no fetch for a {@code null} key, the fetch of
 * a {@code null} value and of a real one, the single fetch, the reset by a new key, the value set by hand, the
 * detection of a change and the actions it produces. The {@link PersistenceContext} and the {@link DSLContext} are
 * Mockito mocks: neither the application nor the database is needed.
 */
@DisplayName("LazyLoader")
@ExtendWith(MockitoExtension.class)
class LazyLoaderTest {

  /** The key of the tests. */
  private static final int KEY = 3;
  /** Another key, to test the reset of the loader. */
  private static final int OTHER_KEY = 4;
  /** A value set by hand, different from every fetched one. */
  private static final int MANUAL_VALUE = 42;

  /** The mocked {@link PersistenceContext}, which only lends its connection. */
  @Mock
  private PersistenceContext persistenceContext;
  /** The mocked {@link DSLContext}, passed through to the fetcher. */
  @Mock
  private DSLContext dslContext;

  /** The number of fetches performed by the fetcher of the tests. */
  private AtomicInteger fetches;

  /** A minimal concrete {@link LazyLoader}, the class under test being abstract. */
  private static final class TestLoader extends LazyLoader<Integer, Integer> {
    /**
     * Creates a loader without key.
     *
     * @param persistenceContext the {@link PersistenceContext}.
     * @param fetcher the fetcher.
     * @param actionsCreator the creator of the actions.
     */
    TestLoader(final PersistenceContext persistenceContext,
               final BiFunction<DSLContext, Integer, Integer> fetcher,
               final Function3<DSLContext, Integer, Integer, List<Action>> actionsCreator) {
      super(persistenceContext, fetcher, actionsCreator);
    }

    /**
     * Creates a loader with a key.
     *
     * @param persistenceContext the {@link PersistenceContext}.
     * @param key the key.
     * @param fetcher the fetcher.
     * @param actionsCreator the creator of the actions.
     */
    TestLoader(final PersistenceContext persistenceContext, final Integer key,
               final BiFunction<DSLContext, Integer, Integer> fetcher,
               final Function3<DSLContext, Integer, Integer, List<Action>> actionsCreator) {
      super(persistenceContext, key, fetcher, actionsCreator);
    }
  }

  /** An {@link Action} that does nothing, produced by the creator of the actions. */
  private static final class NoAction extends Action {
    /** {@inheritDoc} */
    @Override
    void perform(final DSLContext context) {
      // Nothing to perform: the tests only check that the action is produced.
    }
  }

  /** Resets the counter of fetches. */
  @BeforeEach
  void resetFetches() {
    fetches = new AtomicInteger();
  }

  /**
   * Returns a fetcher that counts its calls and returns the key plus one.
   *
   * @return the fetcher.
   */
  private BiFunction<DSLContext, Integer, Integer> incrementingFetcher() {
    return (context, key) -> {
      fetches.incrementAndGet();
      return key + 1;
    };
  }

  /**
   * Returns a creator of actions producing a single {@link NoAction}.
   *
   * @param action the action to produce.
   *
   * @return the creator of actions.
   */
  private static Function3<DSLContext, Integer, Integer, List<Action>> producing(final Action action) {
    return (context, key, value) -> List.of(action);
  }

  /** A loader without key fetches nothing: its value is {@code null} and it stays unfetched. */
  @Test
  void fetchNullKey() {
    final var loader = new TestLoader(persistenceContext, incrementingFetcher(), producing(new NoAction()));

    assertNull(loader.getKey());
    assertNull(loader.getValue(dslContext));
    assertFalse(loader.isFetched());
    assertEquals(0, fetches.get());
  }

  /** A fetched {@code null} value is a real value: the loader is fetched and nothing has changed. */
  @Test
  void fetchNullValue() {
    final var loader = new TestLoader(persistenceContext, KEY, (context, key) -> null, producing(new NoAction()));

    assertNull(loader.getValue(dslContext));
    assertTrue(loader.isFetched());
    assertFalse(loader.hasChanged(dslContext));
  }

  /** A real value is fetched once only, then served from the loader. */
  @Test
  void fetchRealValueOnce() {
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));
    assertFalse(loader.isFetched());

    assertEquals(KEY + 1, loader.getValue(dslContext));
    assertEquals(KEY + 1, loader.getValue(dslContext));
    assertTrue(loader.isFetched());
    assertEquals(1, fetches.get());
  }

  /** {@link LazyLoader#getValue()} borrows a connection of the {@link PersistenceContext} to fetch the value. */
  @Test
  void fetchThroughPersistenceContext() {
    when(persistenceContext.produceInConnection(any())).thenAnswer(
        invocation -> invocation.<Function<DSLContext, Integer>>getArgument(0).apply(dslContext));
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));

    assertEquals(KEY + 1, loader.getValue());
    assertTrue(loader.isFetched());
  }

  /** Setting the same key keeps the fetched value; setting another one resets the loader. */
  @Test
  void setKeyResetsOnChangeOnly() {
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));
    loader.getValue(dslContext);

    loader.setKey(KEY);
    assertTrue(loader.isFetched());

    loader.setKey(OTHER_KEY);
    assertFalse(loader.isFetched());
    assertEquals(OTHER_KEY, loader.getKey());
    assertEquals(OTHER_KEY + 1, loader.getValue(dslContext));
  }

  /** A value set by hand is served without fetch, and differs from the fetched one: the loader has changed. */
  @Test
  void setValueMarksFetchedAndChanged() {
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));

    loader.setValue(MANUAL_VALUE);
    assertTrue(loader.isFetched());
    assertEquals(MANUAL_VALUE, loader.getValue(dslContext));
    assertEquals(0, fetches.get());
    assertTrue(loader.hasChanged(dslContext));
  }

  /** An unfetched loader has not changed and produces no action. */
  @Test
  void unfetchedLoaderHasNoAction() {
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));

    assertFalse(loader.hasChanged(dslContext));
    assertTrue(loader.createActions(dslContext).isEmpty());
  }

  /** A fetched but unchanged loader produces no action. */
  @Test
  void unchangedLoaderHasNoAction() {
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(new NoAction()));
    loader.getValue(dslContext);

    assertTrue(loader.createActions(dslContext).isEmpty());
  }

  /** A changed loader produces the actions of its creator, through {@link ModelActions#fromLazyLoader}. */
  @Test
  void changedLoaderProducesActions() {
    final var action = new NoAction();
    final var loader = new TestLoader(persistenceContext, KEY, incrementingFetcher(), producing(action));
    loader.setValue(MANUAL_VALUE);

    final List<Action> actions = ModelActions.fromLazyLoader(dslContext, loader);
    assertEquals(1, actions.size());
    assertSame(action, actions.getFirst());
  }

}
