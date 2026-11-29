package ch.varani.vorm;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code Ref} is a reference to an entity through a foreign key {@code NOT NULL}: the identifier of the entity, always
 * known, and the entity itself, given when the reference is built from it, or loaded by the repository of the entity
 * on the first call of {@link #get()} for a reference read from the database (lazy loading).
 *
 * <p>A nullable foreign key is an {@link OptionalRef}. Two references are equal when they refer to the same
 * identifier, loaded or not.
 *
 * @param <T> the entity referred to.
 */
public final class Ref<T> {

  /** The identifier of the entity referred to. */
  private final Id<T> id;

  /** The finder loading the entity from its identifier; {@code null} for a reference that cannot load it. */
  private final Function<Id<T>, Optional<T>> finder;

  /** The entity referred to; {@code null} until it is given or loaded. */
  private T entity;

  /**
   * Creates a reference.
   *
   * @param id     the identifier of the entity.
   * @param finder the finder loading the entity, or {@code null} if it cannot be loaded.
   * @param entity the entity, or {@code null} if it is not known yet.
   */
  private Ref(final Id<T> id, final Function<Id<T>, Optional<T>> finder, final T entity) {
    this.id = Objects.requireNonNull(id, "a reference has the identifier of its entity");
    this.finder = finder;
    this.entity = entity;
  }

  /**
   * Gives the reference to an entity known by its identifier only, as a form gives it: enough to persist the foreign
   * key, but unable to load the entity.
   *
   * @param id  the identifier of the entity.
   * @param <T> the entity referred to.
   * @return the reference.
   */
  public static <T> Ref<T> of(final Id<T> id) {
    return new Ref<>(id, null, null);
  }

  /**
   * Gives the reference to an entity already loaded.
   *
   * @param id     the identifier of the entity, which must have been persisted.
   * @param entity the entity.
   * @param <T>    the entity referred to.
   * @return the reference.
   */
  public static <T> Ref<T> to(final Id<T> id, final T entity) {
    return new Ref<>(id, null, Objects.requireNonNull(entity, "the entity of a reference is not null"));
  }

  /**
   * Gives the reference to an entity loaded on demand, as the generated code reads it.
   *
   * @param id     the identifier of the entity.
   * @param finder the finder of the entity, its repository.
   * @param <T>    the entity referred to.
   * @return the reference.
   */
  public static <T> Ref<T> lazy(final Id<T> id, final Function<Id<T>, Optional<T>> finder) {
    return new Ref<>(id, Objects.requireNonNull(finder, "a lazy reference has a finder"), null);
  }

  /**
   * Gives the value of the foreign key of a reference that may be missing, as the generated code writes it.
   *
   * @param ref the reference, {@code null} when the entity refers to nothing yet.
   * @return the value of the identifier, or {@code null} if there is no reference.
   */
  public static Long valueOf(final Ref<?> ref) {
    return ref == null ? null : ref.id.value();
  }

  /**
   * Gives the identifier of the entity referred to, without loading it.
   *
   * @return the identifier.
   */
  public Id<T> id() {
    return id;
  }

  /**
   * Tells whether the entity is known: given, or already loaded.
   *
   * @return {@code true} if {@link #get()} will not read the database.
   */
  public boolean isLoaded() {
    return entity != null;
  }

  /**
   * Gives the entity referred to, loading it on the first call.
   *
   * @return the entity.
   * @throws IllegalStateException if the reference was built from the identifier alone, or if no entity has the
   *                               identifier (which the foreign key forbids).
   */
  public T get() {
    if (entity == null) {
      if (finder == null) {
        throw new IllegalStateException("the entity " + id + " is not loaded: a reference built from its identifier "
                                        + "cannot load it");
      }
      entity = finder.apply(id).orElseThrow(
          () -> new IllegalStateException("no entity has the identifier " + id + ", which a foreign key refers to"));
    }
    return entity;
  }

  /**
   * Tells whether an object is a reference to the same identifier.
   *
   * @param other the object compared.
   * @return {@code true} if it is a {@code Ref} of the same identifier.
   */
  @Override
  public boolean equals(final Object other) {
    return other instanceof final Ref<?> ref && id.equals(ref.id);
  }

  /**
   * Gives the hash code of the identifier, consistent with {@link #equals(Object)}.
   *
   * @return the hash code.
   */
  @Override
  public int hashCode() {
    return id.hashCode();
  }

  /**
   * Describes the reference by its identifier.
   *
   * @return {@code Ref(<identifier>)}.
   */
  @Override
  public String toString() {
    return "Ref(" + id + ")";
  }

}
