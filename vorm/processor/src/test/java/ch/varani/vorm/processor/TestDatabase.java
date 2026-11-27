package ch.varani.vorm.processor;

import ch.varani.vorm.PersistenceContext;
import ch.varani.vorm.codegen.VormGenerator;
import org.jooq.DSLContext;
import org.jooq.codegen.GenerationTool;
import org.jooq.impl.DSL;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.Generator;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.OnError;
import org.jooq.meta.jaxb.Target;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * {@code TestDatabase} is the PostgreSQL of the tests of the processor: it creates a schema of its own, generates its
 * jOOQ code with {@link VormGenerator}, and gives the {@link PersistenceContext} on which the generated repositories
 * run. It is given by {@code VORM_TEST_DB_URL}, {@code VORM_TEST_DB_USER} and {@code VORM_TEST_DB_PASSWORD} (set by
 * the build).
 */
final class TestDatabase implements PersistenceContext, AutoCloseable {

  /** The package of the generated jOOQ code. */
  static final String PACKAGE = "vormtest";

  /** The schema of the tests, of a name of its own. */
  private final String schema = "vorm_processor_" + UUID.randomUUID().toString().replace("-", "");

  /** The connection of the tests. */
  private final Connection connection;

  /** The {@link DSLContext} of the connection. */
  private final DSLContext dslContext;

  /**
   * Opens the connection and creates the schema.
   *
   * @param tables the statements creating the tables, {@code %1$s} standing for the schema.
   * @throws SQLException if the database cannot be reached, or the statements fail.
   */
  TestDatabase(final String tables) throws SQLException {
    connection = DriverManager.getConnection(environment("VORM_TEST_DB_URL"), environment("VORM_TEST_DB_USER"),
                                             environment("VORM_TEST_DB_PASSWORD"));
    dslContext = DSL.using(connection);
    dslContext.execute("create schema " + schema);
    dslContext.execute(tables.formatted(schema));
  }

  /**
   * Reads a variable of the environment of the tests.
   *
   * @param name the name of the variable.
   * @return its value.
   * @throws IllegalStateException if it is not set.
   */
  private static String environment(final String name) {
    final String value = System.getenv(name);
    if (value == null) {
      throw new IllegalStateException(name + " must give the PostgreSQL database of the tests");
    }
    return value;
  }

  /**
   * Generates the jOOQ code of the schema.
   *
   * @param directory the directory of the generated sources.
   * @throws Exception if the generation fails.
   */
  void generate(final Path directory) throws Exception {
    GenerationTool.generate(new Configuration()
        .withOnError(OnError.FAIL)
        .withJdbc(new Jdbc().withUrl(environment("VORM_TEST_DB_URL")).withUser(environment("VORM_TEST_DB_USER"))
                            .withPassword(environment("VORM_TEST_DB_PASSWORD")))
        .withGenerator(new Generator()
            .withName(VormGenerator.class.getName())
            .withDatabase(new Database().withName("org.jooq.meta.postgres.PostgresDatabase")
                                        .withInputSchema(schema)
                                        .withIncludes(".*"))
            .withTarget(new Target().withPackageName(PACKAGE).withDirectory(directory.toString()))));
  }

  /** {@inheritDoc} */
  @Override
  public void consumeInTransaction(final Consumer<DSLContext> usingTransaction) {
    dslContext.transaction(configuration -> usingTransaction.accept(configuration.dsl()));
  }

  /** {@inheritDoc} */
  @Override
  public <T> T produceInTransaction(final Function<DSLContext, T> usingTransaction) {
    return dslContext.transactionResult(configuration -> usingTransaction.apply(configuration.dsl()));
  }

  /** {@inheritDoc} */
  @Override
  public <T> T produceInConnection(final Function<DSLContext, T> usingConnection) {
    return usingConnection.apply(dslContext);
  }

  /**
   * Drops the schema and closes the connection.
   *
   * @throws SQLException if the connection cannot be closed.
   */
  @Override
  public void close() throws SQLException {
    dslContext.execute("drop schema " + schema + " cascade");
    connection.close();
  }

}
