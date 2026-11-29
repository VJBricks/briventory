package ch.varani.vorm.processor;

import java.util.List;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;

/**
 * {@code EntityModel} is an entity checked against the schema, from which the processor generates its metamodel and
 * the base of its repository.
 *
 * @param entity     the class of the entity.
 * @param table      the schema of its table.
 * @param repository the class of its repository.
 * @param attributes its attributes mapped to columns, in the order of their declaration (for a child, those of its
 *                   own table).
 * @param parent     the parent entity of a child ({@code @Extends}), {@code null} otherwise.
 * @param parentKey  the column of a child referring to the primary key of its parent (the primary key of the child
 *                   table), {@code null} otherwise.
 * @param children   the children of a parent (the subclasses its {@code sealed} class permits), empty otherwise.
 */
record EntityModel(TypeElement entity, TableSchema table, TypeElement repository, List<Attribute> attributes,
                   TypeElement parent, ColumnSchema parentKey, List<TypeElement> children) {

  /**
   * Tells whether the entity is the child of another one.
   *
   * @return {@code true} for an entity declaring {@code @Extends}.
   */
  boolean isChild() {
    return parent != null;
  }

  /**
   * Tells whether the entity is abstract: a parent whose children form a partition, never instantiated itself.
   *
   * @return {@code true} if the class of the entity is abstract.
   */
  boolean isAbstract() {
    return entity.getModifiers().contains(Modifier.ABSTRACT);
  }

  /**
   * Gives the attributes of the primary key, for an entity that is not a child (a child has the key of its parent).
   *
   * @return the attributes, in the order of the primary key.
   */
  List<Attribute> primaryKey() {
    return table.primaryKey().stream()
                .map(column -> attributes.stream().filter(attribute -> attribute.column().name().equals(column))
                                         .findFirst().orElseThrow())
                .toList();
  }

  /**
   * Gives the qualified name of the metamodel of the entity, in its package.
   *
   * @return the qualified name of the entity followed by an underscore.
   */
  String metamodel() {
    return entity.getQualifiedName() + "_";
  }

  /**
   * Gives the qualified name of the generated base of the repository, in its package.
   *
   * @return the qualified name of the repository followed by {@code Base}.
   */
  String repositoryBase() {
    return repository.getQualifiedName() + "Base";
  }

}
