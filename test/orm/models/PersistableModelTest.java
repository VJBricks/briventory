package orm.models;

import orm.Model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link PersistableModel}: a model without action of its own runs none before or after its persistence.
 * No dependency: the default implementations never read the database.
 */
@DisplayName("PersistableModel")
class PersistableModelTest {

  /** A model without action of its own. */
  private final PersistableModel<Model> model = new PersistableModel<>() { };

  /** The default implementation runs no action before the persistence. */
  @Test
  @DisplayName("A model without action of its own runs none before its persistence")
  void noPrePersistenceAction() {
    assertTrue(model.getPrePersistenceActions(null).isEmpty());
  }

  /** The default implementation runs no action after the persistence. */
  @Test
  @DisplayName("A model without action of its own runs none after its persistence")
  void noPostPersistenceAction() {
    assertTrue(model.getPostPersistenceActions(null).isEmpty());
  }

}
