package ch.varani.vorm;

import org.jooq.DSLContext;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * {@code PersistenceContext} gives the repositories of vORM their access to the database: a {@link DSLContext} on a
 * connection, or inside a transaction. Every write runs inside a transaction, committed when the function returns and
 * rolled back when it throws. The application implements it on its own pool of connections.
 */
public interface PersistenceContext {

  /**
   * Runs the consumer inside a transaction.
   *
   * @param usingTransaction the work, given a {@link DSLContext} bound to the transaction.
   */
  void consumeInTransaction(Consumer<DSLContext> usingTransaction);

  /**
   * Runs the function inside a transaction and gives its result.
   *
   * @param usingTransaction the work, given a {@link DSLContext} bound to the transaction.
   * @param <T>              the type of the result.
   * @return the result of the function.
   */
  <T> T produceInTransaction(Function<DSLContext, T> usingTransaction);

  /**
   * Runs the function on a connection, outside any transaction of its own; it reads only.
   *
   * @param usingConnection the work, given a {@link DSLContext} bound to the connection.
   * @param <T>             the type of the result.
   * @return the result of the function.
   */
  <T> T produceInConnection(Function<DSLContext, T> usingConnection);

}
