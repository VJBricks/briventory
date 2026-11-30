package ch.varani.vorm.testkit;

import ch.varani.vorm.PersistenceContext;
import ch.varani.vorm.codegen.VormGenerator;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.jooq.codegen.GenerationTool;
import org.jooq.impl.DSL;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.Generator;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.OnError;
import org.jooq.meta.jaxb.Target;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * {@code TestSchema} is the PostgreSQL schema of the tests of the test kit: it creates a schema of its own with the
 * given statements, generates its jOOQ code with {@link VormGenerator} (the schema annotations included), compiles and
 * loads it, and gives the {@link PersistenceContext} of the contracts, on one connection. The database is given by
 * {@code VORM_TEST_DB_URL}, {@code VORM_TEST_DB_USER} and {@code VORM_TEST_DB_PASSWORD} (set by the build).
 */
final class TestSchema implements PersistenceContext, AutoCloseable {

  /** The package of the generated jOOQ code. */
  private static final String PACKAGE = "vormkit";

  /** The schema of the tests, of a name of its own. */
  private final String schema = "vorm_testkit_" + UUID.randomUUID().toString().replace("-", "");

  /** The connection of the tests. */
  private final Connection connection;

  /** The {@link DSLContext} of the connection. */
  private final DSLContext dslContext;

  /** The class loader of the generated jOOQ code, once compiled. */
  private URLClassLoader loader;

  /**
   * Opens the connection and creates the schema.
   *
   * @param statements the statements creating the schema, {@code %1$s} standing for its name.
   * @throws SQLException if the database cannot be reached, or the statements fail.
   */
  TestSchema(final String statements) throws SQLException {
    connection = DriverManager.getConnection(environment("VORM_TEST_DB_URL"), environment("VORM_TEST_DB_USER"),
                                             environment("VORM_TEST_DB_PASSWORD"));
    dslContext = DSL.using(connection);
    dslContext.execute("create schema " + schema);
    dslContext.execute(statements.formatted(schema));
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
   * Generates the jOOQ code of the schema, compiles it and loads it.
   *
   * @param directory the directory of the generated sources and classes.
   * @throws Exception if the generation or the compilation fails.
   */
  void generate(final Path directory) throws Exception {
    final Path sources = directory.resolve("sources");
    final Path classes = Files.createDirectories(directory.resolve("classes"));
    GenerationTool.generate(new Configuration()
        .withOnError(OnError.FAIL)
        .withJdbc(new Jdbc().withUrl(environment("VORM_TEST_DB_URL")).withUser(environment("VORM_TEST_DB_USER"))
                            .withPassword(environment("VORM_TEST_DB_PASSWORD")))
        .withGenerator(new Generator()
            .withName(VormGenerator.class.getName())
            .withDatabase(new Database().withName("org.jooq.meta.postgres.PostgresDatabase")
                                        .withInputSchema(schema)
                                        .withIncludes(".*"))
            .withTarget(new Target().withPackageName(PACKAGE).withDirectory(sources.toString()))));
    final List<Path> files;
    try (Stream<Path> walk = Files.walk(sources)) {
      files = walk.filter(file -> file.toString().endsWith(".java")).toList();
    }
    final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, Locale.ROOT, UTF_8)) {
      if (!compiler.getTask(null, fileManager, null,
                            List.of("-proc:none", "-nowarn", "-d", classes.toString(), "-classpath",
                                    System.getProperty("java.class.path")),
                            null, fileManager.getJavaFileObjectsFromPaths(files)).call()) {
        throw new IllegalStateException("the generated jOOQ code does not compile");
      }
    }
    loader = new URLClassLoader(new URL[] {classes.toUri().toURL()}, TestSchema.class.getClassLoader());
  }

  /**
   * Gives a table of the generated jOOQ code.
   *
   * @param name the simple name of its class, e.g. {@code Parent}.
   * @return the reference instance of the table.
   * @throws ReflectiveOperationException if the class cannot be loaded.
   */
  Table<?> table(final String name) throws ReflectiveOperationException {
    final Class<?> type = loader.loadClass(PACKAGE + ".tables." + name);
    return (Table<?>) type.getDeclaredConstructor().newInstance();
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
   * Drops the schema, closes the class loader and the connection.
   *
   * @throws SQLException if the connection cannot be closed.
   * @throws IOException  if the class loader cannot be closed.
   */
  @Override
  public void close() throws SQLException, IOException {
    dslContext.execute("drop schema " + schema + " cascade");
    loader.close();
    connection.close();
  }

}
