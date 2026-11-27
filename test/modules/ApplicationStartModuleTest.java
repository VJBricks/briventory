package modules;

import com.google.inject.Binding;
import com.google.inject.Key;
import com.google.inject.spi.Element;
import com.google.inject.spi.Elements;
import globalhandlers.ApplicationStart;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test of {@link ApplicationStartModule}, which is not enabled yet: it binds {@link ApplicationStart}. The module
 * is read through the service provider interface of Guice, without creating an injector.
 */
@DisplayName("ApplicationStartModule")
class ApplicationStartModuleTest {

  /** The module binds {@link ApplicationStart}. */
  @Test
  void bindsApplicationStart() {
    final List<Element> elements = Elements.getElements(new ApplicationStartModule());

    assertTrue(elements.stream().anyMatch(element -> element instanceof Binding<?> binding
                                                     && binding.getKey().equals(Key.get(ApplicationStart.class))),
               "ApplicationStart is bound");
  }

}
