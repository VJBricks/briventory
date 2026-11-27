package controllers.storage;

import jupiter.J5WithApplication;
import models.Account;
import models.ContainerType;
import models.LockerSize;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.test.Helpers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rendering tests of the widgets of the storage page listing the unused container types and locker sizes: an
 * administrator sees the names of the unused ones, another account and an empty list render nothing. The templates are
 * rendered directly, with the messages of the shared Play application ({@link J5WithApplication}); no database row is
 * read or written.
 */
@DisplayName("Unused types and sizes widgets")
class UnusedWidgetsTest extends J5WithApplication {

  /** The name of the unused container type of the tests. */
  private static final String TYPE_NAME = "Widget drawer type";
  /** The name of the unused locker size of the tests. */
  private static final String SIZE_NAME = "Widget locker size";
  /** A dimension of the locker size of the tests. */
  private static final double DIMENSION = 12.5;

  /** @return the messages of the application. */
  private Messages messages() {
    return instanceOf(MessagesApi.class).preferred(Helpers.fakeRequest().build());
  }

  /**
   * @param administrator {@code true} for an administrator.
   *
   * @return an account, not persisted.
   */
  private static Account account(final boolean administrator) {
    return new Account().setAdministrator(administrator);
  }

  /** An administrator sees the names of the unused container types. */
  @Test
  @DisplayName("The unused container types are listed to an administrator")
  void testUnusedContainerTypes() {
    final List<ContainerType> types = List.of(new ContainerType(1L, TYPE_NAME, (short) 1, (short) 2, "%d"));
    final String admin = views.html.storage.unusedContainerTypesWidget.render(account(true), types, messages()).body();
    final String other = views.html.storage.unusedContainerTypesWidget.render(account(false), types, messages()).body();
    final String none = views.html.storage.unusedContainerTypesWidget.render(account(true), List.of(), messages())
                                                                     .body();

    assertTrue(admin.contains(TYPE_NAME), "the name of the type is listed");
    assertFalse(other.contains(TYPE_NAME), "another account sees nothing");
    assertTrue(none.isBlank(), "nothing is rendered without unused type");
  }

  /** An administrator sees the names of the unused locker sizes. */
  @Test
  @DisplayName("The unused locker sizes are listed to an administrator")
  void testUnusedLockerSizes() {
    final List<LockerSize> sizes = List.of(new LockerSize(SIZE_NAME, DIMENSION, DIMENSION, DIMENSION));
    final String admin = views.html.storage.unusedLockerSizesWidget.render(account(true), sizes, messages()).body();
    final String other = views.html.storage.unusedLockerSizesWidget.render(account(false), sizes, messages()).body();

    assertTrue(admin.contains(SIZE_NAME), "the name of the size is listed");
    assertFalse(other.contains(SIZE_NAME), "another account sees nothing");
  }

}
