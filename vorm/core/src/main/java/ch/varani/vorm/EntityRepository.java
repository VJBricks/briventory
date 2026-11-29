package ch.varani.vorm;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.ResultQuery;
import org.jooq.impl.DSL;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code EntityRepository} is the base of the repositories of vORM: it reads and writes one {@link Entity}, through
 * the {@link EntityMapping} of its generated metamodel. The annotation processor generates, for every entity, the
 * base {@code <Repository>Base} extending it (with the typed {@code findById}); the repository written by hand extends
 * that base and only adds the business queries, with {@link #findAll(Condition)}, {@link #findOne(Condition)} and
 * {@link #fetch(Function)}.
 *
 * <p>Every read opens a {@link LoadingSession}, which builds the references ({@link Ref}, {@link OptionalRef}) of its
 * entities with the {@link Finders} of the repository: the rows of a read referring to the same entity share one
 * reference, loaded once, on demand.
 *
 * <p>Every write runs in a transaction of the {@link PersistenceContext}: {@link #persist(Object)} and
 * {@link #delete(Object)} open their own; their variants taking a {@link DSLContext} join the transaction of their
 * caller. An entity that is a {@link PersistenceListener} is told after its persistence and before its deletion, in
 * the same transaction.
 *
 * @param <M> the entity.
 */
public abstract class EntityRepository<M> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************

  /** The access to the database. */
  private final PersistenceContext persistenceContext;

  /** The mapping of the entity to its tables. */
  private final EntityMapping<M> mapping;

  /** The finders of the entities that the entity refers to. */
  private final Finders finders;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates the repository.
   *
   * @param persistenceContext the access to the database.
   * @param mapping            the mapping of the entity, from its generated metamodel.
   * @param finders            the finders of the entities that the entity refers to.
   */
  protected EntityRepository(final PersistenceContext persistenceContext, final EntityMapping<M> mapping,
                             final Finders finders) {
    this.persistenceContext = persistenceContext;
    this.mapping = mapping;
    this.finders = finders;
  }

  // *******************************************************************************************************************
  // Reading
  // *******************************************************************************************************************

  /**
   * Gives every entity.
   *
   * @return the entities, in no particular order.
   */
  public final List<M> findAll() {
    return findAll(DSL.noCondition());
  }

  /**
   * Gives the entities satisfying a condition.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return the entities, in no particular order.
   */
  protected final List<M> findAll(final Condition condition) {
    return persistenceContext.produceInConnection(dslContext -> findAll(dslContext, condition));
  }

  /**
   * Gives the entities satisfying a condition, inside the transaction of the caller.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param condition  the condition, on the fields of the metamodel.
   * @return the entities, in no particular order.
   */
  protected final List<M> findAll(final DSLContext dslContext, final Condition condition) {
    final LoadingSession session = new LoadingSession(finders);
    return mapping.select(dslContext).where(condition).fetch(row -> mapping.map(row, session));
  }

  /**
   * Gives the entity satisfying a condition, which a key makes unique.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return the entity, or nothing if no row satisfies the condition.
   * @throws org.jooq.exception.TooManyRowsException if several rows satisfy it.
   */
  protected final Optional<M> findOne(final Condition condition) {
    return persistenceContext.produceInConnection(dslContext -> findOne(dslContext, condition));
  }

  /**
   * Gives the entity satisfying a condition, which a key makes unique, inside the transaction of the
   * caller.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param condition  the condition, on the fields of the metamodel.
   * @return the entity, or nothing if no row satisfies the condition.
   * @throws org.jooq.exception.TooManyRowsException if several rows satisfy it.
   */
  protected final Optional<M> findOne(final DSLContext dslContext, final Condition condition) {
    final LoadingSession session = new LoadingSession(finders);
    return mapping.select(dslContext).where(condition)
                     .fetchOptional(row -> mapping.map(row, session));
  }

  /**
   * Tells whether an entity satisfies a condition.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return {@code true} if at least one row satisfies it.
   */
  protected final boolean exists(final Condition condition) {
    return persistenceContext.produceInConnection(
        dslContext -> dslContext.fetchExists(mapping.select(dslContext).where(condition)));
  }

  /**
   * Gives the entities read by a query of the repository, which selects the columns of the tables of the entity
   * (those that {@code select} of its mapping reads).
   *
   * @param query the query, built on the given {@link DSLContext}.
   * @return the entities, in the order of the query.
   */
  protected final List<M> fetch(final Function<DSLContext, ? extends ResultQuery<? extends Record>> query) {
    return persistenceContext.produceInConnection(dslContext -> {
      final LoadingSession session = new LoadingSession(finders);
      return query.apply(dslContext).fetch(row -> mapping.map(row, session));
    });
  }

  /**
   * Gives the access to the database, for the work of the repository that is not a query of its entity.
   *
   * @return the access to the database.
   */
  protected final PersistenceContext persistenceContext() {
    return persistenceContext;
  }

  // *******************************************************************************************************************
  // Writing
  // *******************************************************************************************************************

  /**
   * Persists an entity in a transaction of its own: inserts it, or updates the row of its primary key (the rows of its
   * parent and its own, for a child). A new entity receives the primary key generated by the database.
   *
   * @param entity the entity.
   * @throws ValidationException if the entity is {@link Validatable} and finds errors in itself.
   */
  public final void persist(final M entity) {
    persistenceContext.consumeInTransaction(dslContext -> persist(dslContext, entity));
  }

  /**
   * Persists an entity inside the transaction of the caller: inserts it, or updates the row of its primary key (the
   * rows of its parent and its own, for a child). A new entity receives the primary key generated by the database;
   * a {@link PersistenceListener} is then told.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param entity     the entity.
   * @throws ValidationException if the entity is {@link Validatable} and finds errors in itself.
   */
  protected final void persist(final DSLContext dslContext, final M entity) {
    if (entity instanceof final Validatable<?> validatable) {
      final List<?> errors = validatable.validate(dslContext);
      if (!errors.isEmpty()) {
        throw new ValidationException(entity.getClass(), errors);
      }
    }
    mapping.persist(dslContext, entity);
    if (entity instanceof final PersistenceListener listener) {
      listener.afterPersist(dslContext);
    }
  }

  /**
   * Deletes an entity, by its primary key, in a transaction of its own (the row of its root, for an entity of an
   * inheritance group: the deletion cascades to its children).
   *
   * @param entity the entity, persisted.
   */
  public final void delete(final M entity) {
    persistenceContext.consumeInTransaction(dslContext -> delete(dslContext, entity));
  }

  /**
   * Deletes an entity, by its primary key, inside the transaction of the caller; a {@link PersistenceListener} is told
   * first.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param entity     the entity, persisted.
   */
  protected final void delete(final DSLContext dslContext, final M entity) {
    if (entity instanceof final PersistenceListener listener) {
      listener.beforeDelete(dslContext);
    }
    mapping.delete(dslContext, entity);
  }

}
