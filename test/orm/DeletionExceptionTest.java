package orm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests of {@link DeletionException}: its message names the class of the refused model. Neither the application
 * nor the database is needed.
 */
@DisplayName("DeletionException")
class DeletionExceptionTest {

  /** The message names the fully qualified class of the model whose deletion was refused, without cause. */
  @Test
  void messageNamesTheConcernedClass() {
    final var exception = new DeletionException(Model.class);

    assertEquals("The validation of orm.Model refused its deletion.", exception.getMessage());
    assertNull(exception.getCause());
  }

}
