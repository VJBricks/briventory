package ch.varani.vorm.processor;

import java.util.List;

import javax.lang.model.element.TypeElement;

/**
 * {@code EntityModel} is an entity checked against the schema, from which the processor generates its metamodel and
 * the base of its repository.
 *
 * @param entity     the class of the entity.
 * @param table      the schema of its table.
 * @param repository the class of its repository.
 * @param attributes its attributes mapped to columns, in the order of their declaration.
 */
record EntityModel(TypeElement entity, TableSchema table, TypeElement repository, List<Attribute> attributes) {

  /**
   * Gives the attributes of the primary key.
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
