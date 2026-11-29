package ch.varani.vorm;

import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SelectJoinStep;

/**
 * {@code EntityMapping} maps an entity to its tables: the table of the entity, joined, for an entity of an inheritance
 * group, with the table of its parent (a child) or with the tables of its children (a parent, read polymorphically). It
 * is generated, in the metamodel {@code <Model>_} of the entity, by the annotation processor of vORM, through the
 * accessors of the entity.
 *
 * @param <M> the entity.
 */
public interface EntityMapping<M> {

  /**
   * Starts the query reading the entities: every column of the table of the entity, or of the join of its tables.
   *
   * @param dslContext the {@link DSLContext} of the connection or of the transaction.
   * @return the query, ready for its {@code WHERE} clause.
   */
  SelectJoinStep<Record> select(DSLContext dslContext);

  /**
   * Builds an entity from a row holding the columns of its tables.
   *
   * @param row     a row read by {@link #select(DSLContext)}, or from a query selecting its columns.
   * @param session the loading session of the read, which builds the references.
   * @return the entity.
   */
  M map(Record row, LoadingSession session);

  /**
   * Writes an entity, inserted or updated: the row of its parent first for a child; its generated identifier is read
   * back into it. A column the database fills (an identity, or a column with a default value) is left untouched while
   * the attribute is {@code null}.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param entity     the entity.
   */
  void persist(DSLContext dslContext, M entity);

  /**
   * Deletes an entity: its row, or, in an inheritance group, the row of its root, whose deletion cascades to the rows
   * of its children.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param entity     the entity.
   */
  void delete(DSLContext dslContext, M entity);

}
