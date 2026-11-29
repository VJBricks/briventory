package ch.varani.vorm;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code Finders} gives, for each entity that the entities of a repository refer to, the finder loading it from its
 * identifier: the {@code findById} of its repository. The generated base of a repository receives the repositories of
 * the entities it refers to by its constructor, and gives their finders to {@link EntityRepository}, which resolves
 * the references of its reads with them.
 *
 * <p>Immutable: {@link #with(Class, Function)} gives new finders.
 */
public final class Finders {

  /** The finders, by the class of the entity they load. */
  private final Map<Class<?>, Function<?, ?>> byEntity;

  /**
   * Creates finders.
   *
   * @param byEntity the finders, by entity.
   */
  private Finders(final Map<Class<?>, Function<?, ?>> byEntity) {
    this.byEntity = Map.copyOf(byEntity);
  }

  /**
   * Gives no finder, for the entities that refer to no other.
   *
   * @return the empty finders.
   */
  public static Finders none() {
    return new Finders(Map.of());
  }

  /**
   * Gives these finders and the finder of an entity.
   *
   * @param entity the class of the entity.
   * @param finder its finder.
   * @param <T>    the entity.
   * @return the new finders.
   */
  public <T> Finders with(final Class<T> entity, final Function<Id<T>, Optional<T>> finder) {
    final Map<Class<?>, Function<?, ?>> next = new HashMap<>(byEntity);
    next.put(entity, finder);
    return new Finders(next);
  }

  /**
   * Gives the finder of an entity.
   *
   * @param entity the class of the entity.
   * @param <T>    the entity.
   * @return its finder.
   * @throws IllegalArgumentException if no finder loads it.
   */
  @SuppressWarnings("unchecked")
  <T> Function<Id<T>, Optional<T>> of(final Class<T> entity) {
    final Function<?, ?> finder = byEntity.get(entity);
    if (finder == null) {
      throw new IllegalArgumentException("no finder loads " + entity.getName() + ": its repository is not given");
    }
    return (Function<Id<T>, Optional<T>>) finder;
  }

}
