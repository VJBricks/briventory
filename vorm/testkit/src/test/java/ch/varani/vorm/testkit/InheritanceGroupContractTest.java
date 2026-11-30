package ch.varani.vorm.testkit;

import ch.varani.vorm.PersistenceContext;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Tests of {@link InheritanceGroupScenarios} and of {@link InheritanceGroupContract}: the scenarios pass on a group
 * whose triggers enforce its constraint, and fail, one by one, on a group whose triggers enforce nothing or are not
 * deferred, or when a transaction is refused by something else than the database; the contract runs them under JUnit.
 *
 * <p>Dependencies: the PostgreSQL of the tests of vORM ({@code VORM_TEST_DB_*}), in which {@link TestSchema} creates a
 * schema of its own, dropped at the end: a partition {@code parent} → {@code {left_child, right_child}}, a coverage
 * {@code cover} → {@code {cover_only}}, and a partition {@code lax} → {@code {lax_a, lax_b}} whose triggers are not
 * deferred and enforce nothing. The function of the triggers is a short version of the one of the applications, for
 * the parents whose child key is named {@code id_<parent>}.
 */
@DisplayName("InheritanceGroupScenarios")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InheritanceGroupContractTest {

  /** The statements creating the schema of the tests, {@code %1$s} standing for its name. */
  private static final String SCHEMA = """
      create function %1$s.trgfunc_check_inheritance_group() returns trigger language plpgsql
          set search_path = %1$s as
      $$
      declare
          parent_key_value text;
          child_count integer;
          has_child boolean;
          i integer;
      begin
          if tg_argv[1] = 'lax' then
              return null; -- declared, never enforced: the contract must fail on it
          end if;
          if tg_table_name = tg_argv[1] then
              parent_key_value := to_jsonb(new) ->> tg_argv[2];
          elsif tg_op = 'DELETE' then
              parent_key_value := to_jsonb(old) ->> ('id_' || tg_argv[1]);
          else
              parent_key_value := to_jsonb(new) ->> ('id_' || tg_argv[1]);
          end if;
          execute format('select count(*) from %%I where %%I = %%L', tg_argv[1], tg_argv[2], parent_key_value)
              into child_count;
          if child_count = 0 then
              return null; -- the parent was deleted
          end if;
          child_count := 0;
          for i in 3 .. tg_nargs - 1 loop
              execute format('select exists(select from %%I where %%I = %%L)', split_part(tg_argv[i], ':', 1),
                             split_part(tg_argv[i], ':', 2), parent_key_value)
                  into has_child;
              if has_child then
                  child_count := child_count + 1;
              end if;
          end loop;
          if (tg_argv[0] = 'coverage' and child_count < 1) or (tg_argv[0] = 'partition' and child_count <> 1) then
              raise exception using errcode = 'check_violation', constraint = tg_name,
                  message = tg_name || ': ' || tg_argv[1] || ' ' || parent_key_value || ' violates its group';
          end if;
          return null;
      end
      $$;
      create table %1$s.parent (id bigserial primary key);
      create table %1$s.left_child (id_parent bigint primary key references %1$s.parent (id) on delete cascade);
      create table %1$s.right_child (id_parent bigint primary key references %1$s.parent (id) on delete cascade,
                                     weight integer not null);
      create constraint trigger trg_inheritance_group_parent_kind after insert on %1$s.parent
          deferrable initially deferred for each row
          execute function %1$s.trgfunc_check_inheritance_group('partition', 'parent', 'id', 'left_child:id_parent',
                                                                 'right_child:id_parent');
      create constraint trigger trg_inheritance_group_parent_kind after insert or update or delete
          on %1$s.left_child deferrable initially deferred for each row
          execute function %1$s.trgfunc_check_inheritance_group('partition', 'parent', 'id', 'left_child:id_parent',
                                                                 'right_child:id_parent');
      create constraint trigger trg_inheritance_group_parent_kind after insert or update or delete
          on %1$s.right_child deferrable initially deferred for each row
          execute function %1$s.trgfunc_check_inheritance_group('partition', 'parent', 'id', 'left_child:id_parent',
                                                                 'right_child:id_parent');
      create table %1$s.cover (id bigserial primary key);
      create table %1$s.cover_only (id_cover bigint primary key references %1$s.cover (id) on delete cascade);
      create constraint trigger trg_inheritance_group_cover_kind after insert on %1$s.cover
          deferrable initially deferred for each row
          execute function %1$s.trgfunc_check_inheritance_group('coverage', 'cover', 'id', 'cover_only:id_cover');
      create constraint trigger trg_inheritance_group_cover_kind after insert or update or delete
          on %1$s.cover_only deferrable initially deferred for each row
          execute function %1$s.trgfunc_check_inheritance_group('coverage', 'cover', 'id', 'cover_only:id_cover');
      create table %1$s.lax (id bigserial primary key);
      create table %1$s.lax_a (id_lax bigint primary key references %1$s.lax (id) on delete cascade);
      create table %1$s.lax_b (id_lax bigint primary key references %1$s.lax (id) on delete cascade);
      create constraint trigger trg_inheritance_group_lax_kind after insert on %1$s.lax for each row
          execute function %1$s.trgfunc_check_inheritance_group('partition', 'lax', 'id', 'lax_a:id_lax',
                                                                 'lax_b:id_lax');
      """;

  /** The weight of the rows of {@code right_child}, a column {@code NOT NULL} of its own. */
  private static final int WEIGHT = 7;

  /** The schema of the tests. */
  private TestSchema schema;

  /**
   * Creates the schema, generates its jOOQ code and loads it.
   *
   * @param directory the directory of the generated sources and classes.
   * @throws Exception if the schema cannot be created, or its code generated.
   */
  @BeforeAll
  void createSchema(@TempDir final Path directory) throws Exception {
    schema = new TestSchema(SCHEMA);
    schema.generate(directory);
  }

  /**
   * Drops the schema.
   *
   * @throws SQLException if the connection cannot be closed.
   * @throws IOException  if the class loader cannot be closed.
   */
  @AfterAll
  void dropSchema() throws SQLException, IOException {
    schema.close();
  }

  // *******************************************************************************************************************
  // Fixtures
  // *******************************************************************************************************************

  /**
   * The fixture of a group of the schema of the tests, which inserts its parent rows with their default values and its
   * children with the default of the fixture, but for {@code right_child}.
   */
  private class Fixture implements InheritanceGroupFixture {

    /** The parent table. */
    private final Table<?> parent;

    /** The trigger of the group. */
    private final String trigger;

    /**
     * Creates the fixture.
     *
     * @param parent  the simple name of the class of the parent table.
     * @param trigger the trigger of the group.
     * @throws ReflectiveOperationException if the table cannot be loaded.
     */
    Fixture(final String parent, final String trigger) throws ReflectiveOperationException {
      this.parent = schema.table(parent);
      this.trigger = trigger;
    }

    /** {@inheritDoc} */
    @Override
    public PersistenceContext persistenceContext() {
      return schema;
    }

    /** {@inheritDoc} */
    @Override
    public Table<?> parent() {
      return parent;
    }

    /** {@inheritDoc} */
    @Override
    public String trigger() {
      return trigger;
    }

    /** {@inheritDoc} */
    @Override
    public Object insertParent(final DSLContext dslContext) {
      return dslContext.insertInto(parent).defaultValues().returning().fetchSingle().get(0);
    }

    /** {@inheritDoc} */
    @Override
    public void insertChild(final DSLContext dslContext, final Table<?> child, final Object key) {
      if ("right_child".equals(child.getName())) {
        dslContext.insertInto(child).set(child.field("id_parent", Long.class), (Long) key)
                  .set(child.field("weight", Integer.class), WEIGHT).execute();
      } else {
        InheritanceGroupFixture.super.insertChild(dslContext, child, key);
      }
    }

  }

  /**
   * Runs every scenario of a group, and gives the ones that pass.
   *
   * @param fixture the fixture of the group.
   * @return whether each scenario passes, by its name, in the order of the scenarios.
   */
  private static Map<String, Boolean> results(final InheritanceGroupFixture fixture) {
    final Map<String, Boolean> results = new LinkedHashMap<>();
    try (Stream<DynamicTest> tests = new InheritanceGroupScenarios(fixture).tests()) {
      tests.forEach(test -> results.put(test.getDisplayName(),
                                        catchThrowable(() -> test.getExecutable().execute()) == null));
    }
    return results;
  }

  // *******************************************************************************************************************
  // Tests
  // *******************************************************************************************************************

  /**
   * On a partition of two children whose triggers enforce it, every test of the contract passes: a parent without
   * child and a parent with both children refused, the deletion of the last child refused, a parent with one child,
   * the change of child and the deletion of the parent committed.
   *
   * @throws ReflectiveOperationException if the table cannot be loaded.
   */
  @Test
  @DisplayName("passes on a partition enforced")
  void partition() throws ReflectiveOperationException {
    assertThat(results(new Fixture("Parent", "trg_inheritance_group_parent_kind"))).containsExactly(
        Map.entry("its triggers are deferrable, initially deferred", true),
        Map.entry("a parent without child", true),
        Map.entry("a parent with a child left_child", true),
        Map.entry("the deletion of the last child left_child", true),
        Map.entry("the deletion of a parent with a child left_child", true),
        Map.entry("a parent with the children left_child and right_child", true),
        Map.entry("the change of a child left_child into right_child", true),
        Map.entry("a parent with a child right_child", true),
        Map.entry("the deletion of the last child right_child", true),
        Map.entry("the deletion of a parent with a child right_child", true),
        Map.entry("the change of a child right_child into left_child", true));
  }

  /**
   * On a coverage of a single child, every test passes: no pair of children, no change of child.
   *
   * @throws ReflectiveOperationException if the table cannot be loaded.
   */
  @Test
  @DisplayName("passes on a coverage of one child")
  void coverage() throws ReflectiveOperationException {
    assertThat(results(new Fixture("Cover", "trg_inheritance_group_cover_kind"))).containsOnlyKeys(
        "its triggers are deferrable, initially deferred", "a parent without child",
        "a parent with a child cover_only", "the deletion of the last child cover_only",
        "the deletion of a parent with a child cover_only").doesNotContainValue(false);
  }

  /**
   * On a partition declared but neither enforced nor deferred, the tests expecting a refusal fail, and so does the
   * test of the deferral; those expecting a commit pass.
   *
   * @throws ReflectiveOperationException if the table cannot be loaded.
   */
  @Test
  @DisplayName("fails on a group not enforced")
  void notEnforced() throws ReflectiveOperationException {
    assertThat(results(new Fixture("Lax", "trg_inheritance_group_lax_kind"))).containsExactly(
        Map.entry("its triggers are deferrable, initially deferred", false),
        Map.entry("a parent without child", false),
        Map.entry("a parent with a child lax_a", true),
        Map.entry("the deletion of the last child lax_a", false),
        Map.entry("the deletion of a parent with a child lax_a", true),
        Map.entry("a parent with the children lax_a and lax_b", false),
        Map.entry("the change of a child lax_a into lax_b", true),
        Map.entry("a parent with a child lax_b", true),
        Map.entry("the deletion of the last child lax_b", false),
        Map.entry("the deletion of a parent with a child lax_b", true),
        Map.entry("the change of a child lax_b into lax_a", true));
  }

  /**
   * A transaction refused by the application, not by the database (no {@link SQLException} among the causes), fails
   * the test expecting the refusal of the triggers.
   *
   * @throws ReflectiveOperationException if the table cannot be loaded.
   */
  @Test
  @DisplayName("fails when the application refuses a transaction")
  void refusedByTheApplication() throws ReflectiveOperationException {
    final Fixture fixture = new Fixture("Parent", "trg_inheritance_group_parent_kind") {
      /** {@inheritDoc} */
      @Override
      public Object insertParent(final DSLContext dslContext) {
        throw new IllegalStateException("refused by the application");
      }
    };
    assertThat(results(fixture)).containsEntry("a parent without child", false);
  }

  /**
   * A trigger that enforces no group of the parent is refused when the contract starts.
   *
   * @throws ReflectiveOperationException if the table cannot be loaded.
   */
  @Test
  @DisplayName("refuses a trigger of no group of the parent")
  void unknownTrigger() throws ReflectiveOperationException {
    final InheritanceGroupScenarios scenarios =
        new InheritanceGroupScenarios(new Fixture("Parent", "trg_inheritance_group_cover_kind"));
    assertThatThrownBy(scenarios::tests)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("no inheritance group of parent is enforced by trg_inheritance_group_cover_kind");
  }

  /**
   * The contract run by JUnit as an application runs it: a test class implementing it, for the partition of
   * {@code parent}, which delegates to its {@link Fixture}.
   */
  @Nested
  @DisplayName("implemented by a test class")
  class Extended implements InheritanceGroupContract {

    /** The fixture of the partition of {@code parent}, which this class delegates to. */
    private final Fixture fixture;

    /**
     * Creates the test class.
     *
     * @throws ReflectiveOperationException if the table cannot be loaded.
     */
    Extended() throws ReflectiveOperationException {
      fixture = new Fixture("Parent", "trg_inheritance_group_parent_kind");
    }

    /** {@inheritDoc} */
    @Override
    public PersistenceContext persistenceContext() {
      return schema;
    }

    /** {@inheritDoc} */
    @Override
    public Table<?> parent() {
      return fixture.parent();
    }

    /** {@inheritDoc} */
    @Override
    public String trigger() {
      return fixture.trigger();
    }

    /** {@inheritDoc} */
    @Override
    public Object insertParent(final DSLContext dslContext) {
      return fixture.insertParent(dslContext);
    }

    /** {@inheritDoc} */
    @Override
    public void insertChild(final DSLContext dslContext, final Table<?> child, final Object key) {
      fixture.insertChild(dslContext, child, key);
    }

  }

}
