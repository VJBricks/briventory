package orm.models;

import org.jooq.DSLContext;
import org.jooq.UpdatableRecord;
import orm.Model;
import orm.Action;

import java.util.Collections;
import java.util.List;

/**
 * A {@code DeletableModel} allows a model to be handled by the deletion process.
 *
 * <p><strong>Note</strong>: {@code M} is a <em>phantom type</em>, used by no method: it binds the model to its
 * {@code orm.Repository<M>}, whose deletion helpers only accept a {@code DeletableModel<M, ?, ?>}, so that a model is
 * never deleted by the repository of another one (<em>java:S2326</em>).</p>
 *
 * @param <M> the specific type of {@link Model}.
 * @param <E> the type of the errors for the validation process.
 * @param <R> the specific subtype of {@link UpdatableRecord} that will be used to delete the model.
 */
@SuppressWarnings("java:S2326")
public interface DeletableModel<M extends Model, E, R extends UpdatableRecord<R>> {

  /**
   * Validates the deletion process for this model and exports all errors found.
   * <p><strong>Note</strong>: the deletion process will be aborted if a non-empty list is returned.</p>
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return a {@link List} containing all {@link E} instances, representing errors.
   */
  default List<E> validateForDeletion(final DSLContext dslContext) {
    return Collections.emptyList();
  }

  /**
   * Returns the {@link R} that will be used to delete this model.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return the {@link R} that will be used to delete this model.
   */
  R createDeletionRecord(DSLContext dslContext);

  /**
   * Returns all {@link Action} instances that have to be performed before the deletion of this model.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return a {@link List} containing the {@link Action} instances to perform before the deletion of this model.
   */
  default List<Action> getPreDeletionActions(final DSLContext dslContext) {
    return Collections.emptyList();
  }

  /**
   * Returns all {@link Action} instances that have to be performed after the deletion of this model.
   *
   * @param dslContext the {@link DSLContext}.
   *
   * @return a {@link List} containing the {@link Action} instances to perform after the deletion of this model.
   */
  default List<Action> getPostDeletionActions(final DSLContext dslContext) {
    return Collections.emptyList();
  }

}
