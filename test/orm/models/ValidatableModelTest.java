package orm.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link ValidatableModel}: a model without rule of its own finds no error. No dependency: the default
 * implementation never reads the database.
 */
@DisplayName("ValidatableModel")
class ValidatableModelTest {

  /** The default implementation finds no error. */
  @Test
  @DisplayName("A model without rule of its own is valid")
  void defaultFindsNoError() {
    final ValidatableModel<String> model = new ValidatableModel<>() { };

    assertTrue(model.validate(null).isEmpty());
  }

}
