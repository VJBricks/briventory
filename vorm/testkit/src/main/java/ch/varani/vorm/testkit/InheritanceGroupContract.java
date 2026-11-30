package ch.varani.vorm.testkit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.stream.Stream;

/**
 * {@code InheritanceGroupContract} is the integration test contract of a constrained inheritance group, as a test class
 * of the application implements it: the test class is the {@link InheritanceGroupFixture} of the group (the access to
 * the database, the parent table, the trigger, the writing of a parent row), and JUnit runs the
 * {@link InheritanceGroupScenarios} of the group as the dynamic tests of the factory it inherits. A test interface, so
 * that the test class keeps its own superclass.
 *
 * <pre>{@code
 * class ContainerKindGroupTest extends J5WithApplication implements InheritanceGroupContract {
 *   public PersistenceContext persistenceContext() { return briventoryDB; }
 *   public Table<?> parent() { return CONTAINER; }
 *   public String trigger() { return "trg_inheritance_group_container_kind"; }
 *   public Object insertParent(final DSLContext dslContext) { ... }
 * }
 * }</pre>
 *
 * <p>The test class keeps its own tests besides those of the contract; its {@code @BeforeEach} methods run before the
 * factory, so the rows they write are there for the scenarios.
 */
public interface InheritanceGroupContract extends InheritanceGroupFixture {

  /**
   * Gives the tests of the contract, for the constraint and the children of the group.
   *
   * @return the dynamic tests of the contract.
   * @throws IllegalStateException if the parent has no group enforced by {@link #trigger()}.
   */
  @TestFactory
  @DisplayName("contract of the inheritance group")
  default Stream<DynamicTest> inheritanceGroupContract() {
    return new InheritanceGroupScenarios(this).tests();
  }

}
