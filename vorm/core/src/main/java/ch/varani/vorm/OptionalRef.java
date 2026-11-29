package ch.varani.vorm;

import java.util.Objects;
import java.util.Optional;

/**
 * {@code OptionalRef} is a reference through a nullable foreign key: either empty, or a {@link Ref} to an entity. The
 * attribute itself is never {@code null}: an entity that refers to nothing holds {@link #empty()}.
 *
 * @param <T> the entity referred to.
 */
public final class OptionalRef<T> {

  /** The empty reference, shared by every type. */
  private static final OptionalRef<?> EMPTY = new OptionalRef<>(null);

  /** The reference, {@code null} when empty. */
  private final Ref<T> ref;

  /**
   * Creates an optional reference.
   *
   * @param ref the reference, {@code null} for the empty one.
   */
  private OptionalRef(final Ref<T> ref) {
    this.ref = ref;
  }

  /**
   * Gives the empty reference.
   *
   * @param <T> the entity referred to.
   * @return the reference to nothing.
   */
  @SuppressWarnings("unchecked")
  public static <T> OptionalRef<T> empty() {
    return (OptionalRef<T>) EMPTY;
  }

  /**
   * Gives the optional reference holding a reference.
   *
   * @param ref the reference.
   * @param <T> the entity referred to.
   * @return the optional reference, present.
   */
  public static <T> OptionalRef<T> of(final Ref<T> ref) {
    return new OptionalRef<>(Objects.requireNonNull(ref, "use OptionalRef.empty() to refer to nothing"));
  }

  /**
   * Gives the value of the foreign key of an optional reference, as the generated code writes it.
   *
   * @param optionalRef the optional reference, {@code null} being taken as empty.
   * @return the value of the identifier, or {@code null} if it refers to nothing.
   */
  public static Long valueOf(final OptionalRef<?> optionalRef) {
    return optionalRef == null ? null : Ref.valueOf(optionalRef.ref);
  }

  /**
   * Tells whether the reference refers to an entity.
   *
   * @return {@code true} if it is not empty.
   */
  public boolean isPresent() {
    return ref != null;
  }

  /**
   * Gives the reference, if any.
   *
   * @return the reference, or nothing if empty.
   */
  public Optional<Ref<T>> ref() {
    return Optional.ofNullable(ref);
  }

  /**
   * Gives the identifier of the entity referred to, without loading it.
   *
   * @return the identifier, or nothing if empty.
   */
  public Optional<Id<T>> id() {
    return ref().map(Ref::id);
  }

  /**
   * Gives the entity referred to, loading it on the first call (see {@link Ref#get()}).
   *
   * @return the entity, or nothing if empty.
   */
  public Optional<T> get() {
    return ref().map(Ref::get);
  }

  /**
   * Tells whether an object is an optional reference to the same identifier, or empty as well.
   *
   * @param other the object compared.
   * @return {@code true} if it is an {@code OptionalRef} of the same reference.
   */
  @Override
  public boolean equals(final Object other) {
    return other instanceof final OptionalRef<?> optionalRef && Objects.equals(ref, optionalRef.ref);
  }

  /**
   * Gives the hash code of the reference, consistent with {@link #equals(Object)}.
   *
   * @return the hash code.
   */
  @Override
  public int hashCode() {
    return Objects.hashCode(ref);
  }

  /**
   * Describes the optional reference.
   *
   * @return {@code OptionalRef(<identifier>)}, or {@code OptionalRef.empty}.
   */
  @Override
  public String toString() {
    return ref == null ? "OptionalRef.empty" : "Optional" + ref;
  }

}
