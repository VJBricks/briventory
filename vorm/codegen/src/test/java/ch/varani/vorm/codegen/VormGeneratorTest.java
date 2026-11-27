package ch.varani.vorm.codegen;

import ch.varani.vorm.Constraint;
import ch.varani.vorm.schema.ReferentialAction;
import ch.varani.vorm.schema.SchemaColumn;
import ch.varani.vorm.schema.SchemaForeignKey;
import ch.varani.vorm.schema.SchemaInheritanceGroup;
import ch.varani.vorm.schema.SchemaTable;
import com.sun.source.util.JavacTask;
import org.jooq.codegen.GenerationTool;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.Generator;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.OnError;
import org.jooq.meta.jaxb.Target;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.MirroredTypeException;
import javax.lang.model.type.MirroredTypesException;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests of {@link VormGenerator}: it generates the jOOQ code of a schema created for the test, which is
 * then compiled by javac, and the schema annotations are read back from the compiled classes as an annotation
 * processor reads them ({@link Elements}).
 *
 * <p>The schema holds a parent table {@code parent} with three inheritance groups — a partition {alpha, beta, gamma}
 * whose triggers are all deferred, a disjunction {epsilon, phi} one trigger of which is not, and the unconstrained
 * child {@code delta} — and tables that are not children: {@code other} (foreign key outside its primary key),
 * {@code journal} (no primary key), {@code alias} (primary key referencing a unique key of the parent), and a
 * table-valued function {@code parents}. One-letter names are avoided: the generated code of jOOQ would not compile
 * without warning. Its {@code trgfunc_check_inheritance_group} is a stub: only the declaration of the triggers is read.
 *
 * <p>It needs a PostgreSQL where the user may create schemas, given by {@code VORM_TEST_DB_URL},
 * {@code VORM_TEST_DB_USER} and {@code VORM_TEST_DB_PASSWORD} (set by the build). Every schema it creates has a name
 * of its own, and is dropped at the end.
 */
@DisplayName("VormGenerator")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VormGeneratorTest {

  /** The package of the generated code. */
  private static final String PACKAGE = "vormtest";

  /** The schema of the test: the inheritance groups of {@code parent}, and tables that are not its children. */
  private static final String SCHEMA = """
      create function %1$s.trgfunc_check_inheritance_group() returns trigger language plpgsql as
      $$ begin return null; end $$;
      create table %1$s.parent (id bigint generated always as identity primary key, code text not null unique,
                                note text, created date not null default current_date);
      create table %1$s.alpha (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.beta (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.gamma (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.delta (id_parent bigint primary key references %1$s.parent (id) on delete cascade,
                               label text);
      create table %1$s.epsilon (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.phi (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.other (id bigint primary key,
                               id_parent bigint references %1$s.parent (id) on delete set null on update restrict,
                               x text, y text, constraint uk_other_xy unique (x, y));
      create table %1$s.journal (id_parent bigint references %1$s.parent (id));
      create table %1$s.alias (code text primary key references %1$s.parent (code));
      create function %1$s.parents() returns table (id bigint) language sql as $$ select id from %1$s.parent $$;
      %2$s
      %3$s
      """;

  /** A deferred trigger of the partition {alpha, beta, gamma} on a table ({@code %1$s} schema, {@code %2$s} table). */
  private static final String KIND = """
      create constraint trigger trg_inheritance_group_parent_kind after insert on %1$s.%2$s
          deferrable initially deferred for each row
      execute function %1$s.trgfunc_check_inheritance_group('partition', 'parent', 'id',
                                                            'alpha:id_parent', 'beta:id_parent', 'gamma:id_parent');
      """;

  /** A trigger of the disjunction {epsilon, phi} ({@code %1$s} schema, {@code %2$s} table, {@code %3$s} deferral). */
  private static final String VARIANT = """
      create constraint trigger trg_inheritance_group_parent_variant after insert on %1$s.%2$s %3$s for each row
      execute function %1$s.trgfunc_check_inheritance_group('disjunction', 'parent', 'id',
                                                            'epsilon:id_parent', 'phi:id_parent');
      """;

  /** The schema of the test. */
  private final String schema = "vorm_" + UUID.randomUUID().toString().replace("-", "");

  /** The schema whose trigger names a table that does not exist. */
  private final String ghostSchema = schema + "_ghost";

  /** The URL of the database of the tests. */
  private final String url = environment("VORM_TEST_DB_URL");

  /** The user of the database of the tests. */
  private final String user = environment("VORM_TEST_DB_USER");

  /** The password of the database of the tests. */
  private final String password = environment("VORM_TEST_DB_PASSWORD");

  /** The elements of the compiled code, as an annotation processor sees them. */
  private Elements elements;

  /** The file manager of the compilation, open while its elements are read. */
  private StandardJavaFileManager fileManager;

  /**
   * Reads a variable of the environment of the tests.
   *
   * @param name the name of the variable.
   * @return its value.
   * @throws IllegalStateException if it is not set.
   */
  private static String environment(final String name) {
    final var value = System.getenv(name);
    if (value == null) {
      throw new IllegalStateException(name + " must give the PostgreSQL database of the tests");
    }
    return value;
  }

  /**
   * Runs SQL statements on the database of the tests.
   *
   * @param sql the statements.
   * @throws SQLException if they fail.
   */
  private void execute(final String sql) throws SQLException {
    try (var connection = DriverManager.getConnection(url, user, password);
         var statement = connection.createStatement()) {
      statement.execute(sql);
    }
  }

  /**
   * Generates the jOOQ code of a schema with {@link VormGenerator}.
   *
   * @param inputSchema the schema.
   * @param directory   the directory of the generated sources.
   * @throws Exception if the generation fails.
   */
  private void generate(final String inputSchema, final Path directory) throws Exception {
    GenerationTool.generate(new Configuration()
        .withOnError(OnError.FAIL)
        .withJdbc(new Jdbc().withUrl(url).withUser(user).withPassword(password))
        .withGenerator(new Generator()
            .withName(VormGenerator.class.getName())
            .withDatabase(new Database().withName("org.jooq.meta.postgres.PostgresDatabase")
                                        .withInputSchema(inputSchema)
                                        .withIncludes(".*"))
            .withTarget(new Target().withPackageName(PACKAGE).withDirectory(directory.toString()))));
  }

  /**
   * Creates the schema of the test, generates its code and compiles it.
   *
   * @param sources the directory of the generated sources.
   * @param classes the directory of the compiled classes.
   * @throws Exception if the schema cannot be created, or the generation or the compilation fails.
   */
  @BeforeAll
  void generateAndCompile(@TempDir final Path sources, @TempDir final Path classes) throws Exception {
    final var triggers = Stream.of("parent", "alpha", "beta", "gamma").map(table -> KIND.formatted(schema, table))
                               .collect(Collectors.joining());
    final var variants = VARIANT.formatted(schema, "parent", "deferrable initially deferred")
                         + VARIANT.formatted(schema, "epsilon", "deferrable initially deferred")
                         + VARIANT.formatted(schema, "phi", "not deferrable");
    execute("create schema " + schema + ";" + SCHEMA.formatted(schema, triggers, variants));
    generate(schema, sources);

    final List<Path> files;
    try (var walk = Files.walk(sources)) {
      files = walk.filter(file -> file.toString().endsWith(".java")).toList();
    }
    final var compiler = ToolProvider.getSystemJavaCompiler();
    final var diagnostics = new DiagnosticCollector<JavaFileObject>();
    fileManager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, UTF_8);
    final var options = List.of("-Xlint:all", "-proc:none", "-d", classes.toString(),
                                "-classpath", System.getProperty("java.class.path"));
    final var task = (JavacTask) compiler.getTask(null, fileManager, diagnostics, options, null,
                                                  fileManager.getJavaFileObjectsFromPaths(files));
    task.analyze();

    assertThat(diagnostics.getDiagnostics()).filteredOn(diagnostic -> diagnostic.getKind() != Diagnostic.Kind.NOTE)
                                            .isEmpty();
    elements = task.getElements();
  }

  /**
   * Closes the compilation and drops the schemas of the test.
   *
   * @throws SQLException if they cannot be dropped.
   * @throws IOException  if the file manager cannot be closed.
   */
  @AfterAll
  void dropSchemas() throws SQLException, IOException {
    if (fileManager != null) {
      fileManager.close();
    }
    execute("drop schema if exists " + schema + " cascade; drop schema if exists " + ghostSchema + " cascade");
  }

  /**
   * Gives a generated class of a table.
   *
   * @param table the name of its class, in the package of the tables.
   * @return the class.
   */
  private TypeElement table(final String table) {
    return elements.getTypeElement(PACKAGE + ".tables." + table);
  }

  /**
   * Gives the name of the class a member of an annotation refers to.
   *
   * @param member the member, which throws the mirror of the class.
   * @return the qualified name of the class.
   */
  private static String referencedClass(final Runnable member) {
    try {
      member.run();
    } catch (final MirroredTypeException e) {
      return e.getTypeMirror().toString();
    }
    throw new AssertionError("The member did not refer to a class");
  }

  /**
   * Gives the names of the classes a member of an annotation refers to.
   *
   * @param member the member, which throws the mirrors of the classes.
   * @return the qualified names of the classes, in their order.
   */
  private static List<String> referencedClasses(final Runnable member) {
    try {
      member.run();
    } catch (final MirroredTypesException e) {
      return e.getTypeMirrors().stream().map(TypeMirror::toString).toList();
    }
    throw new AssertionError("The member did not refer to classes");
  }

  /**
   * Gives the inheritance groups of a parent table, by their children.
   *
   * @param parent the class of the parent table.
   * @return the groups, by the simple names of their children.
   */
  private static Map<List<String>, SchemaInheritanceGroup> groups(final TypeElement parent) {
    return Arrays.stream(parent.getAnnotationsByType(SchemaInheritanceGroup.class))
                 .collect(Collectors.toMap(group -> referencedClasses(group::children).stream()
                                                    .map(name -> name.substring(name.lastIndexOf('.') + 1))
                                                    .toList(),
                                           Function.identity()));
  }

  /** The primary, unique and foreign keys of the tables are written on their classes. */
  @Test
  void keys() {
    final var parent = table("Parent").getAnnotation(SchemaTable.class);
    final var other = table("Other").getAnnotation(SchemaTable.class);

    assertThat(parent.primaryKey()).containsExactly("id");
    assertThat(parent.foreignKeys()).isEmpty();
    assertThat(other.uniqueKeys()).singleElement().satisfies(key -> {
      assertThat(key.name()).isEqualTo("uk_other_xy");
      assertThat(key.columns()).containsExactly("x", "y");
    });
    final SchemaForeignKey foreignKey = other.foreignKeys()[0];
    assertThat(foreignKey.columns()).containsExactly("id_parent");
    assertThat(referencedClass(foreignKey::references)).isEqualTo(PACKAGE + ".tables.Parent");
    assertThat(foreignKey.referencedColumns()).containsExactly("id");
    assertThat(foreignKey.onDelete()).isEqualTo(ReferentialAction.SET_NULL);
    assertThat(foreignKey.onUpdate()).isEqualTo(ReferentialAction.RESTRICT);
    assertThat(table("Alpha").getAnnotation(SchemaTable.class).foreignKeys()[0].onDelete())
        .isEqualTo(ReferentialAction.CASCADE);
    assertThat(table("Journal").getAnnotation(SchemaTable.class).primaryKey()).isEmpty();
  }

  /** Every column has its constant in {@code Columns}, of the name of its field, described by its annotation. */
  @Test
  void columns() {
    final var constants = table("Parent.Columns").getEnclosedElements().stream()
                                            .filter(element -> element.getKind() == ElementKind.FIELD)
                                            .map(VariableElement.class::cast)
                                            .collect(Collectors.toMap(constant -> constant.getSimpleName().toString(),
                                                                      Function.identity()));

    assertThat(constants).containsOnlyKeys("ID", "CODE", "NOTE", "CREATED");
    assertThat(constants.get("NOTE").getConstantValue()).isEqualTo("note");
    final var id = constants.get("ID").getAnnotation(SchemaColumn.class);
    assertThat(id.identity()).isTrue();
    assertThat(id.nullable()).isFalse();
    assertThat(constants.get("NOTE").getAnnotation(SchemaColumn.class).nullable()).isTrue();
    final var created = constants.get("CREATED").getAnnotation(SchemaColumn.class);
    assertThat(created.defaulted()).isTrue();
    assertThat(created.identity()).isFalse();
    assertThat(constants.get("CODE").getAnnotation(SchemaColumn.class).defaulted()).isFalse();
  }

  /**
   * The parent has its constrained groups, read from their triggers, and its unconstrained child; tables referencing
   * it otherwise than by their primary key to its primary key are not children.
   */
  @Test
  void inheritanceGroups() {
    final var groups = groups(table("Parent"));

    assertThat(groups).containsOnlyKeys(List.of("Alpha", "Beta", "Gamma"), List.of("Epsilon", "Phi"), List.of("Delta"));
    final var kind = groups.get(List.of("Alpha", "Beta", "Gamma"));
    assertThat(kind.trigger()).isEqualTo("trg_inheritance_group_parent_kind");
    assertThat(kind.constraint()).isEqualTo(Constraint.PARTITION);
    assertThat(kind.deferred()).isTrue();
    final var variant = groups.get(List.of("Epsilon", "Phi"));
    assertThat(variant.constraint()).isEqualTo(Constraint.DISJUNCTION);
    assertThat(variant.deferred()).as("one trigger of the group is not deferred").isFalse();
    final var delta = groups.get(List.of("Delta"));
    assertThat(delta.constraint()).isEqualTo(Constraint.UNCONSTRAINED);
    assertThat(delta.trigger()).isEmpty();
    assertThat(delta.deferred()).isFalse();
    assertThat(groups(table("Alpha"))).isEmpty();
  }

  /** A table-valued function gets the constants of its columns, but no keys nor groups. */
  @Test
  void tableValuedFunction() {
    final var function = table("Parents");

    assertThat(function.getAnnotation(SchemaTable.class)).isNull();
    assertThat(function.getAnnotationsByType(SchemaInheritanceGroup.class)).isEmpty();
    assertThat(table("Parents.Columns")).isNotNull();
  }

  /**
   * A trigger naming a child table that does not exist fails the generation, with the names of the trigger and of the
   * table.
   *
   * @param sources the directory of the generated sources.
   * @throws SQLException if the schema cannot be created.
   */
  @Test
  void unknownChildFailsTheGeneration(@TempDir final Path sources) throws SQLException {
    execute("create schema " + ghostSchema + ";"
            + "create function " + ghostSchema + ".trgfunc_check_inheritance_group() returns trigger"
            + " language plpgsql as $$ begin return null; end $$;"
            + "create table " + ghostSchema + ".p (id bigint primary key);"
            + "create constraint trigger trg_ghost after insert on " + ghostSchema + ".p"
            + " deferrable initially deferred for each row execute function " + ghostSchema
            + ".trgfunc_check_inheritance_group('coverage', 'p', 'id', 'ghost:id_p')");

    assertThatThrownBy(() -> generate(ghostSchema, sources))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("trg_ghost")
        .hasMessageContaining("ghost");
  }

  /** Every table has its class, the tables that are not children of {@code parent} included. */
  @Test
  void everyTableIsGenerated() {
    assertThat(Stream.of("Parent", "Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Phi", "Other", "Journal",
                               "Alias")
                     .map(this::table)).doesNotContainNull();
  }

}
