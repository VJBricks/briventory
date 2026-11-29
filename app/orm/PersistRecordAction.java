package orm;

import org.jooq.DSLContext;
import org.jooq.UpdatableRecord;

/**
 * {@code PersistRecordAction} persists a single jOOQ {@link UpdatableRecord} that is not wrapped by a model (for
 * instance the record linking an account to the administrators). The record is merged: inserted if it does not exist
 * yet, updated otherwise.
 *
 * @param <R> the precise subtype of {@link UpdatableRecord}.
 */
public final class PersistRecordAction<R extends UpdatableRecord<R>> extends Action {
  /** The record to merge. */
  private final R updatableRecord;

  /**
   * Creates a new {@link PersistRecordAction} merging a record.
   *
   * @param updatableRecord the record to merge, attached to a configuration.
   */
  public PersistRecordAction(final R updatableRecord) {
    this.updatableRecord = updatableRecord;
  }

  /**
   * Performs the persistence.
   *
   * @param dslContext the {@link DSLContext}.
   */
  void perform(final DSLContext dslContext) {
    updatableRecord.merge();
  }

}
