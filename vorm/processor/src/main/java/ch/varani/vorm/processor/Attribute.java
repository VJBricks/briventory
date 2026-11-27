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
 * @param identifier whether it is an {@code Id} of the entity, stored as the value of the identifier.
 * @param primitive  whether its type is primitive, never {@code null}.
 */
record Attribute(VariableElement field, ColumnSchema column, String getter, String setter, boolean primaryKey,
                 boolean identifier, boolean primitive) {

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
