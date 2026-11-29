package ch.varani.vorm;

import org.jooq.DSLContext;

/**
 * {@code PersistenceListener} lets an entity write, in the transaction of its persistence or of its deletion, what its
 * mapping does not write: the {@link EntityRepository} calls it after persisting the entity, and before deleting it.
 *
 * <p>It is the bridge of the relations that vORM does not map yet (the compositions); an entity implements only the
 * methods it needs.
 */
public interface PersistenceListener {

  /**
   * Called after the entity is written (inserted or updated), its generated identifier refreshed.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   */
  default void afterPersist(final DSLContext dslContext) {
    // Nothing to write by default.
  }

  /**
   * Called before the entity is deleted.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   */
  default void beforeDelete(final DSLContext dslContext) {
    // Nothing to delete by default.
  }

}
