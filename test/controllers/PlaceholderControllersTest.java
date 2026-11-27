package controllers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Minimal test of the controllers reserved for the catalogue, empty and without route until their pages are written:
 * {@link GearsController}, {@link PartsController} and {@link SetsController} can be created. No application is
 * needed.
 */
@DisplayName("Placeholder controllers")
class PlaceholderControllersTest {

  /** The three reserved controllers can be created. */
  @Test
  void canBeCreated() {
    assertNotNull(new GearsController());
    assertNotNull(new PartsController());
    assertNotNull(new SetsController());
  }

}
