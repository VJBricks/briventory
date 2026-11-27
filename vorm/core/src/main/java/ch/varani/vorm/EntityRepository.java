package ch.varani.vorm;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.ResultQuery;
import org.jooq.UpdatableRecord;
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
 * <p>Every write runs in a transaction of the {@link PersistenceContext}: {@link #persist(Object)} and
 * {@link #delete(Object)} open their own; their variants taking a {@link DSLContext} join the transaction of their
 * caller.
 *
 * @param <M> the entity.
 * @param <R> the record of the table of the entity.
 */
public abstract class EntityRepository<M, R extends UpdatableRecord<R>> {

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************

  /** The access to the database. */
  private final PersistenceContext persistenceContext;

  /** The mapping of the entity to its table. */
  private final EntityMapping<M, R> mapping;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates the repository.
   *
   * @param persistenceContext the access to the database.
   * @param mapping            the mapping of the entity, from its generated metamodel.
   */
  protected EntityRepository(final PersistenceContext persistenceContext, final EntityMapping<M, R> mapping) {
    this.persistenceContext = persistenceContext;
    this.mapping = mapping;
  }

  // *******************************************************************************************************************
  // Reading
  // *******************************************************************************************************************

  /**
   * Gives every entity of the table.
   *
   * @return the entities, in no particular order.
   */
  public final List<M> findAll() {
    return findAll(DSL.noCondition());
  }

  /**
   * Gives the entities of the table satisfying a condition.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return the entities, in no particular order.
   */
  protected final List<M> findAll(final Condition condition) {
    return persistenceContext.produceInConnection(dslContext -> findAll(dslContext, condition));
  }

  /**
   * Gives the entities of the table satisfying a condition, inside the transaction of the caller.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param condition  the condition, on the fields of the metamodel.
   * @return the entities, in no particular order.
   */
  protected final List<M> findAll(final DSLContext dslContext, final Condition condition) {
    return dslContext.selectFrom(mapping.table()).where(condition).fetch(mapping::map);
  }

  /**
   * Gives the entity of the table satisfying a condition, which a key makes unique.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return the entity, or nothing if no row satisfies the condition.
   * @throws org.jooq.exception.TooManyRowsException if several rows satisfy it.
   */
  protected final Optional<M> findOne(final Condition condition) {
    return persistenceContext.produceInConnection(dslContext -> findOne(dslContext, condition));
  }

  /**
   * Gives the entity of the table satisfying a condition, which a key makes unique, inside the transaction of the
   * caller.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param condition  the condition, on the fields of the metamodel.
   * @return the entity, or nothing if no row satisfies the condition.
   * @throws org.jooq.exception.TooManyRowsException if several rows satisfy it.
   */
  protected final Optional<M> findOne(final DSLContext dslContext, final Condition condition) {
    return dslContext.selectFrom(mapping.table()).where(condition).fetchOptional(mapping::map);
  }

  /**
   * Tells whether a row of the table satisfies a condition.
   *
   * @param condition the condition, on the fields of the metamodel.
   * @return {@code true} if at least one row satisfies it.
   */
  protected final boolean exists(final Condition condition) {
    return persistenceContext.produceInConnection(dslContext -> dslContext.fetchExists(mapping.table(), condition));
  }

  /**
   * Gives the entities read by a query of the repository, which selects the columns of the table (with joins,
   * {@code coerce} brings the result back to the table).
   *
   * @param query the query, built on the given {@link DSLContext}.
   * @return the entities, in the order of the query.
   */
  protected final List<M> fetch(final Function<DSLContext, ? extends ResultQuery<? extends Record>> query) {
    return persistenceContext.produceInConnection(dslContext -> query.apply(dslContext).fetch(mapping::map));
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
   * Persists an entity in a transaction of its own: inserts it, or updates the row of its primary key. A new entity
   * receives the primary key generated by the database.
   *
   * @param entity the entity.
   * @throws ValidationException if the entity is {@link Validatable} and finds errors in itself.
   */
  public final void persist(final M entity) {
    persistenceContext.consumeInTransaction(dslContext -> persist(dslContext, entity));
  }

  /**
   * Persists an entity inside the transaction of the caller: inserts it, or updates the row of its primary key. A new
   * entity receives the primary key generated by the database.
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
    final R row = dslContext.newRecord(mapping.table());
    mapping.write(entity, row);
    row.merge();
    mapping.refresh(entity, row);
  }

  /**
   * Deletes the row of an entity, by its primary key, in a transaction of its own.
   *
   * @param entity the entity, persisted.
   */
  public final void delete(final M entity) {
    persistenceContext.consumeInTransaction(dslContext -> delete(dslContext, entity));
  }

  /**
   * Deletes the row of an entity, by its primary key, inside the transaction of the caller.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param entity     the entity, persisted.
   */
  protected final void delete(final DSLContext dslContext, final M entity) {
    final R row = dslContext.newRecord(mapping.table());
    mapping.write(entity, row);
    row.delete();
  }

}
