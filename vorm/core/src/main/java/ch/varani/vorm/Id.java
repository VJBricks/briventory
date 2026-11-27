package ch.varani.vorm;

/**
 * {@code Id} is the identifier of an entity whose primary key is one {@code bigint} column: typed by the entity, the
 * identifier of a container cannot be given where the one of an account is expected.
 *
 * <p><strong>Note</strong>: {@code M} is a <em>phantom type</em>, used by no component: it only binds the identifier to
 * its entity (<em>java:S2326</em>).</p>
 *
 * @param <M>   the entity identified.
 * @param value the value of the primary key.
 */
@SuppressWarnings("java:S2326")
public record Id<M>(long value) {

  /**
   * Gives the identifier of the given value.
   *
   * @param value the value of the primary key.
   * @param <M>   the entity identified.
   * @return the identifier.
   */
  public static <M> Id<M> of(final long value) {
    return new Id<>(value);
  }

  /**
   * Gives the value of an identifier that may be missing, as a nullable column or a form holds it.
   *
   * @param id the identifier, {@code null} for an entity not persisted yet.
   * @return the value of the identifier, or {@code null} if there is none.
   */
  public static Long valueOf(final Id<?> id) {
    return id == null ? null : id.value();
  }

  /**
   * Gives the value of the identifier, as it is written in a URL or a form.
   *
   * @return the decimal value of the primary key.
   */
  @Override
  public String toString() {
    return Long.toString(value);
  }

}
