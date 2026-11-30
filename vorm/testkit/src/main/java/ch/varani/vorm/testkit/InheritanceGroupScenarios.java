package ch.varani.vorm.testkit;

import ch.varani.vorm.Constraint;
import ch.varani.vorm.schema.SchemaInheritanceGroup;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.function.Executable;
import org.opentest4j.AssertionFailedError;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * {@code InheritanceGroupScenarios} are the scenarios of the integration test contract of a constrained inheritance
 * group: they prove against the database that the deferred constraint triggers of the group <em>behave</em> as its
 * {@link Constraint} says, where the annotation processor of vORM proves only that they are declared. They read the
 * group from the {@link SchemaInheritanceGroup} that vORM generated on the jOOQ class of the parent table of their
 * {@link InheritanceGroupFixture}, and give, as dynamic tests:
 * <ul>
 *   <li>the triggers are {@code DEFERRABLE INITIALLY DEFERRED};</li>
 *   <li>a parent without child, with one child of each table, with two children of different tables: committed or
 *       refused as the constraint admits 0, 1 or 2 children;</li>
 *   <li>the deletion of the last child: refused if the constraint requires a child;</li>
 *   <li>the change of child (one deleted, another inserted, in one transaction): committed;</li>
 *   <li>the deletion of the parent: committed, its child deleted by cascade.</li>
 * </ul>
 * A refusal is the {@code check_violation} (SQLSTATE {@value #CHECK_VIOLATION}) raised at the commit, its message
 * naming the trigger, found among the causes of what the transaction threw.
 *
 * <p>Each dynamic test writes the parents it needs, in transactions of the persistence context of the fixture, and
 * deletes them at its end with {@link InheritanceGroupFixture#deleteParent(DSLContext, Object)}: the tests are
 * independent of each other, and may run concurrently with other tests. A test class runs them by implementing
 * {@link InheritanceGroupContract}.
 */
public final class InheritanceGroupScenarios {

  // *******************************************************************************************************************
  // Constants
  // *******************************************************************************************************************

  /** The SQLSTATE of a {@code check_violation}, raised by the triggers of a group when its constraint is broken. */
  public static final String CHECK_VIOLATION = "23514";

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************

  /** The fixture of the group. */
  private final InheritanceGroupFixture fixture;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates the scenarios of a group.
   *
   * @param fixture the fixture of the group.
   */
  public InheritanceGroupScenarios(final InheritanceGroupFixture fixture) {
    this.fixture = fixture;
  }

  // *******************************************************************************************************************
  // The scenarios
  // *******************************************************************************************************************

  /**
   * Gives the tests of the contract, for the constraint and the children of the group.
   *
   * @return the dynamic tests of the contract.
   * @throws IllegalStateException if the parent has no group enforced by the trigger of the fixture.
   */
  public Stream<DynamicTest> tests() {
    final SchemaInheritanceGroup group = group();
    final Constraint constraint = group.constraint();
    final List<Table<?>> children = Arrays.stream(group.children()).map(this::table).toList();
    final List<DynamicTest> tests = new ArrayList<>();
    tests.add(dynamicTest("its triggers are deferrable, initially deferred",
                          () -> assertTrue(group.deferred(),
                                           fixture.trigger() + " is DEFERRABLE INITIALLY DEFERRED")));
    tests.add(dynamicTest("a parent without child", () -> scenario(
        keys -> expect(constraint.admits(0), () -> commitParent(keys, List.of())))));
    for (final Table<?> child : children) {
      tests.add(dynamicTest("a parent with a child " + child.getName(), () -> scenario(
          keys -> expect(constraint.admits(1), () -> commitParent(keys, List.of(child))))));
      tests.add(dynamicTest("the deletion of the last child " + child.getName(), () -> scenario(keys -> {
        final Object key = commitParent(keys, List.of(child));
        expect(constraint.admits(0), () -> fixture.persistenceContext().consumeInTransaction(
            dslContext -> deleteChild(dslContext, child, key)));
      })));
      tests.add(dynamicTest("the deletion of a parent with a child " + child.getName(), () -> scenario(keys -> {
        final Object key = commitParent(keys, List.of(child));
        fixture.persistenceContext().consumeInTransaction(dslContext -> fixture.deleteParent(dslContext, key));
        assertEquals(0, count(child, key), "the child row is deleted with its parent");
      })));
      for (final Table<?> other : children.subList(children.indexOf(child) + 1, children.size())) {
        tests.add(dynamicTest("a parent with the children " + child.getName() + " and " + other.getName(),
                              () -> scenario(keys -> expect(constraint.admits(2),
                                                            () -> commitParent(keys, List.of(child, other))))));
      }
      for (final Table<?> other : children) {
        if (other != child) {
          tests.add(dynamicTest("the change of a child " + child.getName() + " into " + other.getName(),
                                () -> scenario(keys -> change(keys, child, other))));
        }
      }
    }
    return tests.stream();
  }

  // *******************************************************************************************************************
  // Scenarios
  // *******************************************************************************************************************

  /**
   * Runs a scenario of the contract, then deletes the parent rows it wrote, committed or not.
   *
   * @param scenario the scenario, given the list to which it adds the keys of the parents it writes.
   */
  private void scenario(final Consumer<List<Object>> scenario) {
    final List<Object> keys = new ArrayList<>();
    try {
      scenario.accept(keys);
    } finally {
      fixture.persistenceContext().consumeInTransaction(
          dslContext -> keys.forEach(key -> fixture.deleteParent(dslContext, key)));
    }
  }

  /**
   * Writes a parent row and children of it, in a transaction.
   *
   * @param keys     the keys of the parents of the scenario, to which the key of the new parent is added.
   * @param children the child tables, a row of each written for the parent.
   * @return the value of the primary key of the parent row.
   */
  private Object commitParent(final List<Object> keys, final List<Table<?>> children) {
    return fixture.persistenceContext().produceInTransaction(dslContext -> {
      final Object key = fixture.insertParent(dslContext);
      keys.add(key);
      children.forEach(child -> fixture.insertChild(dslContext, child, key));
      return key;
    });
  }

  /**
   * Changes the child of a committed parent, in one transaction, which commits; the parent then has the new child
   * only.
   *
   * @param keys  the keys of the parents of the scenario.
   * @param child the child table of the former child.
   * @param other the child table of the new child.
   */
  private void change(final List<Object> keys, final Table<?> child, final Table<?> other) {
    final Object key = commitParent(keys, List.of(child));
    fixture.persistenceContext().consumeInTransaction(dslContext -> {
      deleteChild(dslContext, child, key);
      fixture.insertChild(dslContext, other, key);
    });
    assertEquals(0, count(child, key), "the former child row is deleted");
    assertEquals(1, count(other, key), "the new child row is written");
  }

  /**
   * Asserts that a transaction commits, or that the triggers of the group refuse it.
   *
   * @param admitted    {@code true} if the constraint of the group admits the result of the transaction.
   * @param transaction the transaction.
   */
  private void expect(final boolean admitted, final Executable transaction) {
    if (admitted) {
      assertDoesNotThrow(transaction, "the transaction commits");
    } else {
      assertRefused(transaction);
    }
  }

  /**
   * Asserts that the triggers of the group refuse a transaction: it throws, and the causes of what it threw hold the
   * {@code check_violation} of the trigger.
   *
   * @param transaction the transaction.
   */
  private void assertRefused(final Executable transaction) {
    final String trigger = fixture.trigger();
    final Throwable thrown = assertThrows(Exception.class, transaction, "the transaction is refused by " + trigger);
    for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
      if (cause instanceof final SQLException sqlException) {
        assertEquals(CHECK_VIOLATION, sqlException.getSQLState(), "the SQLSTATE of the refusal");
        assertTrue(sqlException.getMessage().contains(trigger), "the refusal names " + trigger);
        return;
      }
    }
    throw new AssertionFailedError("the transaction is not refused by the database: " + thrown, thrown);
  }

  // *******************************************************************************************************************
  // Tables
  // *******************************************************************************************************************

  /**
   * Gives the group of the parent enforced by the trigger of the fixture.
   *
   * @return the group, as vORM generated it on the parent table.
   * @throws IllegalStateException if the parent has no such group.
   */
  private SchemaInheritanceGroup group() {
    return Arrays.stream(fixture.parent().getClass().getAnnotationsByType(SchemaInheritanceGroup.class))
                 .filter(group -> group.trigger().equals(fixture.trigger()))
                 .findFirst()
                 .orElseThrow(() -> new IllegalStateException(
                     "no inheritance group of " + fixture.parent().getName() + " is enforced by " + fixture.trigger()));
  }

  /**
   * Gives the table of a jOOQ class of the schema of the parent.
   *
   * @param type the generated jOOQ class of a child table.
   * @return the table.
   * @throws java.util.NoSuchElementException if the schema of the parent has no table of this class.
   */
  private Table<?> table(final Class<? extends Table<?>> type) {
    return fixture.parent().getSchema().getTables().stream().filter(type::isInstance).findFirst().orElseThrow();
  }

  /**
   * Deletes the row of a child table for a parent row.
   *
   * @param dslContext the {@link DSLContext} of the transaction.
   * @param child      the child table.
   * @param key        the value of the primary key of the parent row.
   */
  private static void deleteChild(final DSLContext dslContext, final Table<?> child, final Object key) {
    dslContext.deleteFrom(child).where(InheritanceGroupFixture.key(child).eq(key)).execute();
  }

  /**
   * Counts the rows of a table of the group for a parent row, as committed.
   *
   * @param table the table.
   * @param key   the value of the primary key of the parent row.
   * @return the number of rows, 0 or 1.
   */
  private int count(final Table<?> table, final Object key) {
    return fixture.persistenceContext().produceInConnection(
        dslContext -> dslContext.fetchCount(table, InheritanceGroupFixture.key(table).eq(key)));
  }

}
