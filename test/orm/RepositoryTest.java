package orm;

import com.google.inject.Injector;
import jooq.tables.records.AccountRecord;
import org.jooq.DSLContext;
import org.jooq.RecordMapper;
import org.jooq.ResultQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import orm.models.DeletableModel;
import orm.models.PersistableModel3;
import orm.models.PersistableModel4;
import orm.models.PersistableModel5;
import orm.models.ValidatableModel;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the generic helpers of {@link Repository} that no repository of the application uses yet: the
 * persistence of a model of three, four and five records, the reading helpers working on a given {@link DSLContext}
 * ({@code fetchOne}, {@code fetchSingle}, {@code fetchSingleInto}), the deletion (refused, or with its actions), the
 * {@link DeleteAction} of a single model and the {@link ModelLoader} created with a key. It also tests
 * {@link RepositoriesHandler#inject}, which creates and caches the repositories.
 * <p>The {@link PersistenceContext}, the {@link DSLContext}, the records and the queries are Mockito mocks: neither the
 * application nor the database is needed.</p>
 */
@DisplayName("Repository")
@ExtendWith(MockitoExtension.class)
class RepositoryTest {

  /** The number of records of the model of the tests, hence of refreshes after a full persistence. */
  private static final int RECORDS = 5;
  /** The number of records written by a persistence of the third level. */
  private static final int THREE_RECORDS = 3;
  /** The number of records written by a persistence of the fourth level. */
  private static final int FOUR_RECORDS = 4;
  /** The key of the loaders of the tests. */
  private static final long KEY = 7L;
  /** The value read by {@code fetchSingleInto}. */
  private static final String VALUE = "value";

  /** The mocked {@link PersistenceContext}, which lends the mocked {@link DSLContext}. */
  @Mock
  private PersistenceContext persistenceContext;
  /** The mocked {@link DSLContext}. */
  @Mock
  private DSLContext dslContext;
  /** The mocked record of every level of the model. */
  @Mock
  private AccountRecord accountRecord;
  /** The mocked query of the reading helpers. */
  @Mock
  private ResultQuery<AccountRecord> query;

  /** The repository under test. */
  private FiveRecordsRepository repository;
  /** The model of the tests. */
  private FiveRecordsModel model;

  /** An {@link Action} counting its executions. */
  private static final class CountingAction extends Action {
    /** The number of executions. */
    private int performed;

    /** {@inheritDoc} */
    @Override
    void perform(final DSLContext context) {
      performed++;
    }
  }

  /** A model persisted through five records, deletable through the first one. */
  private static final class FiveRecordsModel extends Model
      implements PersistableModel5<FiveRecordsModel, AccountRecord, AccountRecord, AccountRecord, AccountRecord,
      AccountRecord>, ValidatableModel<String>, DeletableModel<FiveRecordsModel, String, AccountRecord> {

    /** The record of every level. */
    private final AccountRecord accountRecord;
    /** The action performed before the persistence and the deletion. */
    private final CountingAction before = new CountingAction();
    /** The action performed after the persistence and the deletion. */
    private final CountingAction after = new CountingAction();
    /** The errors of the validations. */
    private List<String> errors = List.of();
    /** The number of refreshes received. */
    private int refreshes;

    /**
     * Creates the model.
     *
     * @param accountRecord the record of every level.
     */
    FiveRecordsModel(final AccountRecord accountRecord) {
      this.accountRecord = accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public List<String> validate(final DSLContext context) {
      return errors;
    }

    /** {@inheritDoc} */
    @Override
    public List<String> validateForDeletion(final DSLContext context) {
      return errors;
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createDeletionRecord(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public List<Action> getPrePersistenceActions(final DSLContext context) {
      return List.of(before);
    }

    /** {@inheritDoc} */
    @Override
    public List<Action> getPostPersistenceActions(final DSLContext context) {
      return List.of(after);
    }

    /** {@inheritDoc} */
    @Override
    public List<Action> getPreDeletionActions(final DSLContext context) {
      return List.of(before);
    }

    /** {@inheritDoc} */
    @Override
    public List<Action> getPostDeletionActions(final DSLContext context) {
      return List.of(after);
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createRecord1(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public void refresh1(final AccountRecord r) {
      refreshes++;
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createRecord2(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public void refresh2(final AccountRecord r2) {
      refreshes++;
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createRecord3(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public void refresh3(final AccountRecord r3) {
      refreshes++;
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createRecord4(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public void refresh4(final AccountRecord r4) {
      refreshes++;
    }

    /** {@inheritDoc} */
    @Override
    public AccountRecord createRecord5(final DSLContext context) {
      return accountRecord;
    }

    /** {@inheritDoc} */
    @Override
    public void refresh5(final AccountRecord r5) {
      refreshes++;
    }
  }

  /** The repository of {@link FiveRecordsModel}, exposing the protected helpers of {@link Repository}. */
  private static final class FiveRecordsRepository extends Repository<FiveRecordsModel> {

    /**
     * Creates the repository.
     *
     * @param persistenceContext the {@link PersistenceContext}.
     */
    FiveRecordsRepository(final PersistenceContext persistenceContext) {
      super(persistenceContext);
    }

    /**
     * Persists a model through its first three records only.
     *
     * @param model the model.
     */
    void persistThree(final FiveRecordsModel model) {
      persist((PersistableModel3<FiveRecordsModel, AccountRecord, AccountRecord, AccountRecord>
                   & ValidatableModel<String>) model);
    }

    /**
     * Persists a model through its first four records only.
     *
     * @param model the model.
     */
    void persistFour(final FiveRecordsModel model) {
      persist((PersistableModel4<FiveRecordsModel, AccountRecord, AccountRecord, AccountRecord, AccountRecord>
                   & ValidatableModel<String>) model);
    }

    /**
     * Persists a model through its five records.
     *
     * @param model the model.
     */
    void persistFive(final FiveRecordsModel model) {
      persist(model);
    }

    /**
     * Deletes a model in a transaction of its own.
     *
     * @param model the model.
     */
    void deleteOne(final FiveRecordsModel model) {
      deleteInTransaction(model);
    }

    /**
     * Reads one model through the given {@link DSLContext}.
     *
     * @param factory the mapper.
     * @param context the {@link DSLContext}.
     * @param query the query.
     *
     * @return the model.
     */
    FiveRecordsModel one(final Mapper<AccountRecord, FiveRecordsModel> factory, final DSLContext context,
                         final Function<DSLContext, ResultQuery<AccountRecord>> query) {
      return fetchOne(factory, context, query);
    }

    /**
     * Reads the single model of a query.
     *
     * @param factory the mapper.
     * @param query the query.
     *
     * @return the model.
     */
    FiveRecordsModel single(final Mapper<AccountRecord, FiveRecordsModel> factory,
                            final Function<DSLContext, ResultQuery<AccountRecord>> query) {
      return fetchSingle(factory, query);
    }

    /**
     * Reads the single value of a query.
     *
     * @param query the query.
     *
     * @return the value.
     */
    String singleValue(final Function<DSLContext, ResultQuery<AccountRecord>> query) {
      return fetchSingleInto(String.class, query);
    }

    /**
     * Creates a loader of a model, for a key.
     *
     * @param key the key.
     * @param model the model the loader fetches.
     *
     * @return the loader.
     */
    ModelLoader<Long, FiveRecordsModel> loader(final Long key, final FiveRecordsModel model) {
      return createModelLoader(key, (context, k) -> model, (context, k, m) -> List.of());
    }
  }

  /** Creates the repository and the model of a test. */
  @BeforeEach
  void prepare() {
    repository = new FiveRecordsRepository(persistenceContext);
    model = new FiveRecordsModel(accountRecord);
  }

  /** Makes the mocked {@link PersistenceContext} run its transactions with the mocked {@link DSLContext}. */
  private void lendTransactions() {
    doAnswer(invocation -> {
      invocation.<Consumer<DSLContext>>getArgument(0).accept(dslContext);
      return null;
    }).when(persistenceContext).consumeInTransaction(any());
  }

  /** Makes the mocked {@link PersistenceContext} run its readings with the mocked {@link DSLContext}. */
  private void lendConnections() {
    when(persistenceContext.produceInConnection(any())).thenAnswer(
        invocation -> invocation.<Function<DSLContext, Object>>getArgument(0).apply(dslContext));
  }

  /** A model of three records is validated, its actions performed, and its three records merged and refreshed. */
  @Test
  void persistThreeRecords() {
    lendTransactions();

    repository.persistThree(model);

    verify(accountRecord, times(THREE_RECORDS)).merge();
    assertEquals(THREE_RECORDS, model.refreshes);
    assertEquals(1, model.before.performed);
    assertEquals(1, model.after.performed);
  }

  /** A model of four records has its four records merged and refreshed. */
  @Test
  void persistFourRecords() {
    lendTransactions();

    repository.persistFour(model);

    verify(accountRecord, times(FOUR_RECORDS)).merge();
    assertEquals(FOUR_RECORDS, model.refreshes);
  }

  /** A model of five records has its five records merged and refreshed. */
  @Test
  void persistFiveRecords() {
    lendTransactions();

    repository.persistFive(model);

    verify(accountRecord, times(RECORDS)).merge();
    assertEquals(RECORDS, model.refreshes);
  }

  /** An invalid model is refused before any action or record, with a {@link PersistenceException}. */
  @Test
  void persistInvalidModel() {
    lendTransactions();
    model.errors = List.of("invalid");

    assertThrows(PersistenceException.class, () -> repository.persistFive(model));
    verify(accountRecord, never()).merge();
    assertEquals(0, model.before.performed);
  }

  /** A deletion performs the actions before and after, around the deletion of the record. */
  @Test
  void deleteWithActions() {
    lendTransactions();

    repository.deleteOne(model);

    verify(accountRecord).delete();
    assertEquals(1, model.before.performed);
    assertEquals(1, model.after.performed);
  }

  /** A deletion refused by its validation throws a {@link DeletionException}, and deletes nothing. */
  @Test
  void deleteRefused() {
    lendTransactions();
    model.errors = List.of("in use");

    assertThrows(DeletionException.class, () -> repository.deleteOne(model));
    verify(accountRecord, never()).delete();
    assertEquals(0, model.before.performed);
  }

  /** The {@link DeleteAction} of a single model deletes it in the transaction of the caller. */
  @Test
  void deleteActionOfOneModel() {
    new DeleteAction<>(repository, model).perform(dslContext);

    verify(accountRecord).delete();
  }

  /** {@code fetchOne} on a given {@link DSLContext} maps the record of the query with the factory. */
  @Test
  void fetchOneOnContext() {
    when(query.fetchOne(ArgumentMatchers.<RecordMapper<AccountRecord, FiveRecordsModel>>any())).thenAnswer(
        invocation -> invocation.<RecordMapper<AccountRecord, FiveRecordsModel>>getArgument(0).map(accountRecord));

    assertSame(model, repository.one(r -> model, dslContext, context -> query));
  }

  /** {@code fetchSingle} maps the single record of the query with the factory. */
  @Test
  void fetchSingleRecord() {
    lendConnections();
    when(query.fetchSingle(ArgumentMatchers.<RecordMapper<AccountRecord, FiveRecordsModel>>any())).thenAnswer(
        invocation -> invocation.<RecordMapper<AccountRecord, FiveRecordsModel>>getArgument(0).map(accountRecord));

    assertSame(model, repository.single(r -> model, context -> query));
  }

  /** {@code fetchSingleInto} converts the single record of the query into the requested type. */
  @Test
  void fetchSingleValue() {
    lendConnections();
    when(query.fetchSingleInto(String.class)).thenReturn(VALUE);

    assertEquals(VALUE, repository.singleValue(context -> query));
  }

  /** A {@link ModelLoader} created with a key holds it, and fetches its model with it. */
  @Test
  void modelLoaderWithKey() {
    final ModelLoader<Long, FiveRecordsModel> loader = repository.loader(KEY, model);

    assertEquals(KEY, loader.getKey());
    assertSame(model, loader.getValue(dslContext));
  }

  /** Without injector, no repository can be created: a {@link RepositoryException} is thrown. */
  @Test
  void injectWithoutInjector() {
    final ConcurrentMap<Class<?>, Object> dictionary = new ConcurrentHashMap<>();

    assertThrows(RepositoryException.class,
                 () -> RepositoriesHandler.inject(null, dictionary, FiveRecordsRepository.class));
  }

  /**
   * A repository the injector cannot create is reported by a {@link RepositoryException} wrapping the failure.
   *
   * @param injector the mocked {@link Injector}, failing to create the repository.
   */
  @Test
  void injectFailure(@Mock final Injector injector) {
    final IllegalStateException failure = new IllegalStateException("no constructor");
    when(injector.getInstance(FiveRecordsRepository.class)).thenThrow(failure);
    final ConcurrentMap<Class<?>, Object> dictionary = new ConcurrentHashMap<>();

    final RepositoryException exception = assertThrows(
        RepositoryException.class, () -> RepositoriesHandler.inject(injector, dictionary, FiveRecordsRepository.class));
    assertSame(failure, exception.getCause());
  }

  /**
   * A repository is created once by the injector, then served from the dictionary.
   *
   * @param injector the mocked {@link Injector}, creating the repository.
   */
  @Test
  void injectCachesTheRepository(@Mock final Injector injector) {
    when(injector.getInstance(FiveRecordsRepository.class)).thenReturn(repository);
    final ConcurrentMap<Class<?>, Object> dictionary = new ConcurrentHashMap<>();

    assertSame(repository, RepositoriesHandler.inject(injector, dictionary, FiveRecordsRepository.class));
    assertSame(repository, RepositoriesHandler.inject(injector, dictionary, FiveRecordsRepository.class));
    verify(injector, times(1)).getInstance(FiveRecordsRepository.class);
  }

}
