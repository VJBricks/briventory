package ch.varani.vorm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link ValidationException}: it names the entity refused and keeps a copy of its errors, which are
 * not serialised. No dependency.
 */
@DisplayName("ValidationException")
class ValidationExceptionTest {

  /** The exception gives the entity and the errors, and its message names the entity and counts the errors. */
  @Test
  @DisplayName("gives the entity and its errors")
  void givesTheEntityAndItsErrors() {
    final ValidationException exception = new ValidationException(String.class, List.of("blank", "too long"));

    assertThat(exception.getEntity()).isEqualTo(String.class);
    assertThat(exception.getErrors()).isEqualTo(List.of("blank", "too long"));
    assertThat(exception).hasMessage("java.lang.String is not valid: 2 error(s)");
  }

  /** The exception keeps a copy of the errors: a later change of the list given does not reach it. */
  @Test
  @DisplayName("keeps a copy of the errors")
  void keepsACopyOfTheErrors() {
    final List<String> errors = new ArrayList<>(List.of("blank"));
    final ValidationException exception = new ValidationException(String.class, errors);
    errors.add("too long");

    assertThat(exception.getErrors()).isEqualTo(List.of("blank"));
  }

  /**
   * A deserialised exception still names the entity, and gives no error, their type being the application's.
   *
   * @throws IOException            never: the stream is in memory.
   * @throws ClassNotFoundException never: the class is on the class path.
   */
  @Test
  @DisplayName("is serialised without its errors")
  void isSerialisedWithoutItsErrors() throws IOException, ClassNotFoundException {
    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
      output.writeObject(new ValidationException(String.class, List.of("blank")));
    }
    try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
      final ValidationException exception = (ValidationException) input.readObject();

      assertThat(exception.getEntity()).isEqualTo(String.class);
      assertThat(exception.getErrors()).isEmpty();
    }
  }

}
