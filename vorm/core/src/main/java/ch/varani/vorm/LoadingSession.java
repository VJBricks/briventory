package ch.varani.vorm;

import java.util.HashMap;
import java.util.Map;

/**
 * {@code LoadingSession} builds the references of the entities of one read of a repository: the rows referring to the
 * same entity share one {@link Ref}, so that the entity is loaded once for all of them, on the first call of
 * {@link Ref#get()}. A session lives as long as the read; the references it gives load their entity later, through the
 * finders of the repository.
 */
public final class LoadingSession {

  /** The finders of the entities referred to. */
  private final Finders finders;

  /** The references given so far, by entity and identifier. */
  private final Map<Class<?>, Map<Long, Ref<?>>> refs = new HashMap<>();

  /**
   * Opens a session.
   *
   * @param finders the finders of the entities referred to.
   */
  LoadingSession(final Finders finders) {
    this.finders = finders;
  }

  /**
   * Gives the reference of a foreign key read in a row.
   *
   * @param entity the class of the entity referred to.
   * @param id     the value of the foreign key, {@code null} when the row has none.
   * @param <T>    the entity referred to.
   * @return the reference, shared by the rows of the session referring to the same entity, or {@code null} for a
   *     {@code NULL} key.
   */
  @SuppressWarnings("unchecked")
  public <T> Ref<T> ref(final Class<T> entity, final Long id) {
    if (id == null) {
      return null;
    }
    return (Ref<T>) refs.computeIfAbsent(entity, type -> new HashMap<>())
                        .computeIfAbsent(id, value -> Ref.lazy(Id.of(value), finders.of(entity)));
  }

  /**
   * Gives the optional reference of a nullable foreign key read in a row.
   *
   * @param entity the class of the entity referred to.
   * @param id     the value of the foreign key, {@code null} when the row refers to nothing.
   * @param <T>    the entity referred to.
   * @return the optional reference, empty for a {@code NULL} key.
   */
  public <T> OptionalRef<T> optionalRef(final Class<T> entity, final Long id) {
    return id == null ? OptionalRef.empty() : OptionalRef.of(ref(entity, id));
  }

}
