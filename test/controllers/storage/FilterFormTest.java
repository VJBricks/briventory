package controllers.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit test of the accessors of {@link FilterForm} that the binding of the storage page uses: the identifiers of the
 * container type and of the locker size kept. No application is needed.
 */
@DisplayName("FilterForm")
class FilterFormTest {

  /** The identifier of the container type of the test. */
  private static final Long CONTAINER_TYPE = 3L;
  /** The identifier of the locker size of the test. */
  private static final Long LOCKER_SIZE = 5L;

  /** The identifiers are empty by default, and kept once given. */
  @Test
  void keepsTheIdentifiers() {
    final FilterForm form = new FilterForm();
    assertNull(form.getIdContainerType());
    assertNull(form.getIdLockerSize());

    form.setIdContainerType(CONTAINER_TYPE);
    form.setIdLockerSize(LOCKER_SIZE);

    assertEquals(CONTAINER_TYPE, form.getIdContainerType());
    assertEquals(LOCKER_SIZE, form.getIdLockerSize());
  }

}
