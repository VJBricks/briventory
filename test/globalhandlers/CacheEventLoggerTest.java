package globalhandlers;

import org.ehcache.event.CacheEvent;
import org.ehcache.event.EventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test of {@link CacheEventLogger}: an event of a cache, a Mockito mock, is logged with its key, its type and its
 * old and new values. No application is needed.
 */
@DisplayName("CacheEventLogger")
class CacheEventLoggerTest {

  /** Every attribute of the event is read to be logged. */
  @Test
  @DisplayName("An event is logged with its key, type and values")
  void testOnEvent() {
    @SuppressWarnings("unchecked")
    final CacheEvent<Object, Object> event = mock(CacheEvent.class);
    when(event.getKey()).thenReturn("key");
    when(event.getType()).thenReturn(EventType.CREATED);

    new CacheEventLogger().onEvent(event);

    verify(event).getKey();
    verify(event).getType();
    verify(event).getOldValue();
    verify(event).getNewValue();
  }

}
