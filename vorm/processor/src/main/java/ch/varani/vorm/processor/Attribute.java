package ch.varani.vorm.processor;

import javax.lang.model.element.VariableElement;

/**
 * {@code Attribute} is an attribute of an entity mapped to a column, checked against the schema.
 *
 * @param field      the field of the attribute.
 * @param column     the column it maps.
 * @param getter     the name of its getter.
 * @param setter     the name of its setter.
 * @param primaryKey whether it is a column of the primary key.
 * @param kind       how the column is held: a value, the {@code Id} of the entity, or a reference.
 * @param primitive  whether its type is primitive, never {@code null}.
 * @param reference  the entity referred to and its repository, for a {@code Ref} or an {@code OptionalRef};
 *                   {@code null} otherwise.
 */
record Attribute(VariableElement field, ColumnSchema column, String getter, String setter, boolean primaryKey,
                 Kind kind, boolean primitive, Reference reference) {

  /** How an attribute holds its column. */
  enum Kind {

    /** The value of the column, of its Java type. */
    VALUE,

    /** An {@code Id} of the entity, stored as the value of the identifier. */
    IDENTIFIER,

    /** A {@code Ref}, stored as the value of the foreign key ({@code NOT NULL}). */
    REF,

    /** An {@code OptionalRef}, stored as the value of the foreign key or {@code NULL}. */
    OPTIONAL_REF

  }

  /**
   * Tells whether the attribute is the {@code Id} of the entity.
   *
   * @return {@code true} for an identifier.
   */
  boolean identifier() {
    return kind == Kind.IDENTIFIER;
  }

  /**
   * Gives the name of the attribute.
   *
   * @return the name of the field.
   */
  String name() {
    return field.getSimpleName().toString();
  }

  /**
   * Gives the name of the constant of the attribute in the metamodel.
   *
   * @return the name of the attribute in upper snake_case.
   */
  String constant() {
    return Names.constant(name());
  }

}
