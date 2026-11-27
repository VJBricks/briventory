package orm;

import org.jooq.DSLContext;

import java.util.function.Consumer;

/**
 * {@code Action} is the root of every unit of work executed by a {@link Repository} around a persistence or a deletion
 * (for instance persisting a related record, or deleting the dependent models first).
 * <p>The {@link #perform(DSLContext)} method is package-private, so that only the {@code orm} package can trigger an
 * action, always inside the transaction of the {@link Repository}.</p>
 */
public abstract class Action {

  /**
   * Creates an action from a unit of work, for the repositories of vORM, which are not {@link Repository} instances,
   * while the models of the former ORM still persist the models of vORM they hold.
   *
   * @param work the work, given the {@link DSLContext} of the transaction.
   *
   * @return the action.
   */
  public static Action of(final Consumer<DSLContext> work) {
    return new Action() {
      @Override
      void perform(final DSLContext dslContext) {
        work.accept(dslContext);
      }
    };
  }

  /**
   * Performs the corresponding action.
   *
   * @param dslContext the {@link DSLContext}.
   */
  abstract void perform(DSLContext dslContext);

}
