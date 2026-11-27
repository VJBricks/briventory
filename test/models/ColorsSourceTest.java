package models;

import ch.varani.vorm.Id;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.data.validation.ValidationError;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of {@link ColorsSource}, a source of the colours of the catalogue: its accessors, and its validation
 * requiring a name and a URL. The validation reads nothing from the database, so no application is needed.
 */
@DisplayName("ColorsSource")
class ColorsSourceTest {

  /** The identifier of the source of the tests. */
  private static final long ID = 7L;

  /** A source with a name and a URL is valid, and keeps the values it is given. */
  @Test
  @DisplayName("A complete source is valid")
  void testValid() {
    final ColorsSource source = new ColorsSource(ID, "BrickLink", "https://www.bricklink.com");
    assertTrue(source.validate(null).isEmpty());
    assertEquals(Id.of(ID), source.getId());
    assertEquals("BrickLink", source.getName());
    source.setName("Rebrickable").setUrl("https://rebrickable.com");
    assertEquals("Rebrickable", source.getName());
    assertEquals("https://rebrickable.com", source.getUrl());
  }

  /** A blank name and a missing URL are both reported. */
  @Test
  @DisplayName("A blank name and a missing URL are reported")
  void testInvalid() {
    final List<ValidationError> errors = new ColorsSource(ID, " ", null).validate(null);
    assertEquals(List.of("name", "url"), errors.stream().map(ValidationError::key).toList());
  }

}
