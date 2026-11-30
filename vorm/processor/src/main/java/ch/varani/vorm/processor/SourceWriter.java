package ch.varani.vorm.processor;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.lang.model.element.TypeElement;

/**
 * {@code SourceWriter} writes the sources generated for an {@link EntityModel}: the metamodel of the entity, in its
 * package, and the base of its repository, in the package of the repository. Every type is written by its qualified
 * name, so that no import can clash with a name of the application.
 *
 * <p>The metamodel of an entity that is not a child holds the static {@code read}, {@code write} and {@code delete}
 * of its row, which its mapping, and the mappings of its children, call. A parent maps its children polymorphically:
 * it reads its table joined with theirs and builds the child whose row exists, and persists an entity through the
 * mapping of its class. A child reads the table of its parent joined with its own, and persists the row of its parent
 * before its own.
 */
final class SourceWriter {

  /** The annotation marking the generated classes. */
  private static final String GENERATED = "@ch.varani.vorm.Generated(\"" + VormProcessor.class.getName() + "\")\n";

  /** The header of a method of the mapping overriding {@code EntityMapping}. */
  private static final String OVERRIDE = "    /** {@inheritDoc} */\n    @Override\n";

  /** The indentation of a statement of a method of the mapping. */
  private static final String STATEMENT = "      ";

  /** The start of the declaration of a local variable, in a method of the mapping. */
  private static final String LOCAL = STATEMENT + "final ";

  /** The call writing the row of an entity, after the name of a metamodel. */
  private static final String WRITE = ".write(dslContext, entity);\n";

  /** The class literal of an entity, after its name, followed by the next argument of the call. */
  private static final String CLASS_ARGUMENT = ".class, ";

  /** The end of a generated method, followed by the blank line before the next member. */
  private static final String END_OF_METHOD = "  }\n\n";

  /** The model written. */
  private final EntityModel model;

  /** The model of the parent of a child, {@code null} otherwise. */
  private final EntityModel parent;

  /** The models of the children of a parent, empty otherwise. */
  private final List<EntityModel> children;

  /** The qualified name of the class of the entity. */
  private final String entity;

  /**
   * Creates the writer of an entity.
   *
   * @param model  the model of the entity.
   * @param models the models of the round, by entity, which hold those of its parent and of its children.
   */
  SourceWriter(final EntityModel model, final Map<TypeElement, EntityModel> models) {
    this.model = model;
    this.parent = models.get(model.parent());
    this.children = model.children().stream().map(models::get).toList();
    this.entity = model.entity().getQualifiedName().toString();
  }

  // *******************************************************************************************************************
  // Names
  // *******************************************************************************************************************

  /**
   * Gives the package of a qualified name, written as the package declaration of a source.
   *
   * @param qualifiedName the qualified name of a class.
   * @return the declaration, or nothing for the unnamed package.
   */
  private static String packageDeclaration(final String qualifiedName) {
    final int dot = qualifiedName.lastIndexOf('.');
    return dot < 0 ? "" : "package " + qualifiedName.substring(0, dot) + ";\n\n";
  }

  /**
   * Gives the simple name of a qualified name.
   *
   * @param qualifiedName the qualified name of a class.
   * @return its simple name.
   */
  private static String simpleName(final String qualifiedName) {
    return qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
  }

  /**
   * Gives the expression of the reference instance of a table.
   *
   * @param table the schema of the table.
   * @return the qualified name of the static field of its jOOQ class.
   */
  private static String table(final TableSchema table) {
    return table.table().getQualifiedName() + "." + table.instance();
  }

  /**
   * Gives the expression of a field of a table.
   *
   * @param table  the schema of the table.
   * @param column the column.
   * @return the {@code TableField} of the column, on the reference instance of the table.
   */
  private static String field(final TableSchema table, final ColumnSchema column) {
    return table(table) + "." + column.field();
  }

  /**
   * Gives the expression of the value of the primary key of an entity that is not a child, of one column (the
   * identifier that its children have).
   *
   * @param keyed the model holding the key.
   * @return the expression, on {@code entity}.
   */
  private static String keyValue(final EntityModel keyed) {
    return value(keyed.primaryKey().getFirst());
  }

  // *******************************************************************************************************************
  // Metamodel
  // *******************************************************************************************************************

  /**
   * Writes the metamodel of the entity: a field of its table per attribute, the static access to its row (for an
   * entity that is not a child), and its mapping.
   *
   * @return the source of the metamodel.
   */
  String metamodel() {
    final String name = simpleName(model.metamodel());
    final String recordType = model.table().recordType().toString();
    final StringBuilder source = new StringBuilder(packageDeclaration(model.metamodel()));
    source.append("/**\n * The metamodel of {@link ").append(entity).append("}, mapped to the table {@code ")
          .append(model.table().name())
          .append("}: a field of the table per attribute, and the mapping of the entity.\n")
          .append(" * Generated by vORM, never edited.\n */\n").append(GENERATED)
          .append("public final class ").append(name).append(" {\n");
    for (final Attribute attribute : model.attributes()) {
      source.append("\n  /** The column {@code ").append(attribute.column().name()).append("} of the attribute {@code ")
            .append(attribute.name()).append("}. */\n  public static final org.jooq.TableField<").append(recordType)
            .append(", ").append(attribute.column().type()).append("> ").append(attribute.constant()).append(" = ")
            .append(field(model.table(), attribute.column())).append(";\n");
    }
    source.append("\n  /** The mapping of the entity to its tables. */\n")
          .append("  public static final ch.varani.vorm.EntityMapping<").append(entity)
          .append("> MAPPING = new Mapping();\n\n")
          .append("  /** No instance: the class holds constants and functions only. */\n  private ").append(name)
          .append("() {\n  }\n\n");
    if (!model.isChild()) {
      source.append(rowAccess(recordType));
    }
    return source.append(mapping(name)).append("}\n").toString();
  }

  /**
   * Writes the static access to the row of an entity that is not a child: {@code read}, {@code write} and
   * {@code delete}, which its children call for the row of their parent.
   *
   * @param recordType the type of the records of the table.
   * @return the source of the three functions.
   */
  private String rowAccess(final String recordType) {
    final String table = table(model.table());
    final StringBuilder source = new StringBuilder();
    source.append("  /**\n   * Reads the attributes of {@link ").append(entity).append("} from a row.\n   *\n")
          .append("   * @param entity  the entity, or a child of it.\n   * @param row     the row.\n")
          .append("   * @param session the loading session of the read.\n   */\n")
          .append("  public static void read(final ").append(entity)
          .append(" entity, final org.jooq.Record row,\n                          final ch.varani.vorm.LoadingSession")
          .append(" session) {\n");
    model.attributes().forEach(attribute -> source.append(outdent(read(attribute))));
    source.append(END_OF_METHOD)
          .append("  /**\n   * Writes the row of {@code ").append(model.table().name())
          .append("} of an entity, inserted or updated, and reads its generated key back.\n   *\n")
          .append("   * @param dslContext the {@link org.jooq.DSLContext} of the transaction.\n")
          .append("   * @param entity     the entity, or a child of it.\n   */\n")
          .append("  public static void write(final org.jooq.DSLContext dslContext, final ").append(entity)
          .append(" entity) {\n    final ").append(recordType).append(" row = dslContext.newRecord(").append(table)
          .append(");\n");
    model.attributes().forEach(attribute -> source.append(outdent(write(attribute))));
    source.append("    row.merge();\n");
    model.primaryKey().forEach(attribute -> source.append(outdent(read(attribute))));
    final String condition = model.primaryKey().stream()
                                  .map(attribute -> attribute.constant() + ".eq(" + value(attribute) + ")")
                                  .collect(Collectors.joining(".and(")) + ")".repeat(model.primaryKey().size() - 1);
    return source.append(END_OF_METHOD)
                 .append("  /**\n   * Deletes the row of {@code ").append(model.table().name())
                 .append("} of an entity, by its primary key: the deletion cascades to the rows of its children.\n")
                 .append("   *\n   * @param dslContext the {@link org.jooq.DSLContext} of the transaction.\n")
                 .append("   * @param entity     the entity, or a child of it.\n   */\n")
                 .append("  public static void delete(final org.jooq.DSLContext dslContext, final ").append(entity)
                 .append(" entity) {\n    dslContext.deleteFrom(").append(table).append(").where(").append(condition)
                 .append(").execute();\n  }\n\n")
                 .append(childrenDeletion())
                 .toString();
  }

  /**
   * Writes the static deletion of the rows of the children of a parent, which the change of subtype calls before it
   * writes the entity of its new type: the row of each child table of the group, by the key of the entity.
   *
   * @return the source of {@code deleteChildren}, or nothing for an entity without children.
   */
  private String childrenDeletion() {
    if (children.isEmpty()) {
      return "";
    }
    final String key = keyValue(model);
    return "  /**\n   * Deletes the rows of the children of an entity, keeping the row of {@code "
           + model.table().name() + "}: the change of subtype\n"
           + "   * writes the row of the new child afterwards, in the same transaction.\n   *\n"
           + "   * @param dslContext the {@link org.jooq.DSLContext} of the transaction.\n"
           + "   * @param entity     the entity, or a child of it.\n   */\n"
           + "  public static void deleteChildren(final org.jooq.DSLContext dslContext, final " + entity
           + " entity) {\n"
           + children.stream().map(child -> "    dslContext.deleteFrom(" + table(child.table()) + ").where("
                                            + field(child.table(), child.parentKey()) + ".eq(" + key
                                            + ")).execute();\n")
                     .collect(Collectors.joining())
           + END_OF_METHOD;
  }

  /**
   * Removes a level of indentation from statements written for the methods of the mapping, for a static function of
   * the metamodel.
   *
   * @param statements the statements.
   * @return the statements, two spaces less indented.
   */
  private static String outdent(final String statements) {
    return statements.replaceAll("(?m)^ {2}", "");
  }

  /**
   * Writes the mapping of the entity.
   *
   * @param name the simple name of the metamodel.
   * @return the source of the nested class {@code Mapping}.
   */
  private String mapping(final String name) {
    return "  /** The mapping of the entity, through its accessors. */\n  " + GENERATED.replace("\n", "\n  ")
           + "private static final class Mapping implements ch.varani.vorm.EntityMapping<" + entity + "> {\n\n"
           + OVERRIDE + "    public org.jooq.SelectJoinStep<org.jooq.Record> select("
           + "final org.jooq.DSLContext dslContext) {\n"
           + "      return dslContext.select().from(" + from() + ");\n    }\n\n"
           + OVERRIDE + "    public " + entity + " map(final org.jooq.Record row, "
           + "final ch.varani.vorm.LoadingSession session) {\n" + map(name) + "    }\n\n"
           + OVERRIDE + "    public void persist(final org.jooq.DSLContext dslContext, final " + entity
           + " entity) {\n" + persist(name) + "    }\n\n"
           + OVERRIDE + "    public void delete(final org.jooq.DSLContext dslContext, final " + entity
           + " entity) {\n      " + (model.isChild() ? parent.metamodel() : name)
           + ".delete(dslContext, entity);\n    }\n\n  }\n\n";
  }

  /**
   * Writes the tables the entity is read from: the table of the parent joined with the table of a child; the table of
   * a parent left joined with the tables of its children; the table alone otherwise.
   *
   * @return the expression of the {@code FROM} clause.
   */
  private String from() {
    final String table = table(model.table());
    if (model.isChild()) {
      final String parentTable = table(parent.table());
      return parentTable + ".join(" + table + ").on(" + field(model.table(), model.parentKey()) + ".eq("
             + field(parent.table(), parent.primaryKey().getFirst().column()) + "))";
    }
    final String key = field(model.table(), model.primaryKey().getFirst().column());
    return table + children.stream()
                           .map(child -> ".leftJoin(" + table(child.table()) + ").on("
                                         + field(child.table(), child.parentKey()) + ".eq(" + key + "))")
                           .collect(Collectors.joining());
  }

  /**
   * Writes the body of {@code map}: a parent builds the child whose row exists, then, if it is concrete, itself; an
   * entity reads its attributes, those of its parent first for a child.
   *
   * @param name the simple name of the metamodel.
   * @return the statements.
   */
  private String map(final String name) {
    final StringBuilder source = new StringBuilder();
    for (final EntityModel child : children) {
      source.append("      if (row.get(").append(field(child.table(), child.parentKey()))
            .append(") != null) {\n        return ").append(child.metamodel())
            .append(".MAPPING.map(row, session);\n      }\n");
    }
    if (model.isAbstract()) {
      return source.append("      throw new IllegalStateException(\"the row \" + row.get(")
                   .append(field(model.table(), model.primaryKey().getFirst().column())).append(") + \" of ")
                   .append(model.table().name()).append(" has no child: its partition is broken\");\n").toString();
    }
    source.append(LOCAL).append(entity).append(" entity = new ").append(entity).append("();\n");
    if (model.isChild()) {
      source.append(STATEMENT).append(parent.metamodel()).append(".read(entity, row, session);\n");
      model.attributes().forEach(attribute -> source.append(read(attribute)));
    } else {
      source.append(STATEMENT).append(name).append(".read(entity, row, session);\n");
    }
    return source.append("      return entity;\n").toString();
  }

  /**
   * Writes the body of {@code persist}: a parent persists an entity through the mapping of its class; a child writes
   * the row of its parent, then its own; an entity alone writes its row.
   *
   * @param name the simple name of the metamodel.
   * @return the statements.
   */
  private String persist(final String name) {
    if (model.isChild()) {
      final StringBuilder source = new StringBuilder();
      source.append(STATEMENT).append(parent.metamodel()).append(WRITE)
            .append(LOCAL).append(model.table().recordType()).append(" row = dslContext.newRecord(")
            .append(table(model.table())).append(");\n")
            .append("      row.set(").append(field(model.table(), model.parentKey())).append(", ")
            .append(keyValue(parent)).append(");\n");
      model.attributes().forEach(attribute -> source.append(write(attribute)));
      return source.append("      row.merge();\n").toString();
    }
    if (children.isEmpty()) {
      return STATEMENT + name + WRITE;
    }
    return "      switch (entity) {\n"
           + children.stream().map(child -> "        case " + child.entity().getQualifiedName() + " child -> "
                                            + child.metamodel() + ".MAPPING.persist(dslContext, child);\n")
                     .collect(Collectors.joining())
           + (model.isAbstract() ? "" : "        default -> " + name + WRITE)
           + "      }\n";
  }

  /**
   * Writes the statement setting an attribute of the entity from the row.
   *
   * @param attribute the attribute.
   * @return the statement.
   */
  private static String read(final Attribute attribute) {
    final String value = "row.get(" + attribute.constant() + ")";
    final String converted = switch (attribute.kind()) {
      case IDENTIFIER -> "ch.varani.vorm.Id.of(" + value + ")";
      case REF -> "session.ref(" + attribute.reference().entity().getQualifiedName() + CLASS_ARGUMENT + value + ")";
      case OPTIONAL_REF -> "session.optionalRef(" + attribute.reference().entity().getQualifiedName() + CLASS_ARGUMENT
                           + value + ")";
      case VALUE -> value;
    };
    return "      entity." + attribute.setter() + "(" + converted + ");\n";
  }

  /**
   * Gives the expression of the value of the column of an attribute of {@code entity}: the attribute itself, or the
   * value of its identifier or of its reference.
   *
   * @param attribute the attribute.
   * @return the expression, on {@code entity}.
   */
  private static String value(final Attribute attribute) {
    return value(attribute, "entity");
  }

  /**
   * Gives the expression of the value of the column of an attribute of an entity held by a variable.
   *
   * @param attribute the attribute.
   * @param variable  the name of the variable holding the entity.
   * @return the expression, on the variable.
   */
  private static String value(final Attribute attribute, final String variable) {
    final String getter = variable + "." + attribute.getter() + "()";
    return switch (attribute.kind()) {
      case IDENTIFIER -> "ch.varani.vorm.Id.valueOf(" + getter + ")";
      case REF -> "ch.varani.vorm.Ref.valueOf(" + getter + ")";
      case OPTIONAL_REF -> "ch.varani.vorm.OptionalRef.valueOf(" + getter + ")";
      case VALUE -> getter;
    };
  }

  /**
   * Writes the statements setting a column of the row from the entity. A column filled by the database is left
   * untouched while the attribute is {@code null}; an {@code Id} or a reference is written as its value.
   *
   * @param attribute the attribute.
   * @return the statements.
   */
  private static String write(final Attribute attribute) {
    if (attribute.primitive() || !(attribute.identifier() || attribute.column().filledByDatabase())) {
      return "      row.set(" + attribute.constant() + ", " + value(attribute) + ");\n";
    }
    final String local = attribute.name() + "Value";
    return LOCAL + attribute.column().type() + " " + local + " = " + value(attribute) + ";\n"
           + "      if (" + local + " != null) {\n"
           + "        row.set(" + attribute.constant() + ", " + local + ");\n      }\n";
  }

  // *******************************************************************************************************************
  // Repository base
  // *******************************************************************************************************************

  /**
   * Gives the entities that the entities of the repository refer to: those of the entity, of its parent and of its
   * children (a parent reads them all), each once.
   *
   * @return the references, in the order of the attributes.
   */
  private List<Reference> references() {
    return Stream.concat(Stream.concat(Stream.of(model), Stream.ofNullable(parent)), children.stream())
                 .flatMap(member -> member.attributes().stream())
                 .map(Attribute::reference)
                 .filter(Objects::nonNull)
                 .distinct()
                 .toList();
  }

  /**
   * Gives the name of the parameter of the repository of an entity referred to.
   *
   * @param reference the entity referred to.
   * @return the simple name of its repository, starting with a lower case letter.
   */
  private static String parameter(final Reference reference) {
    return Names.decapitalize(reference.repository().getSimpleName().toString());
  }

  /**
   * Writes the base of the repository of the entity: its constructor, given the repositories of the entities it
   * refers to, and the typed {@code findById} (by the identifier of the parent, for a child).
   *
   * @return the source of the base of the repository.
   */
  String repositoryBase() {
    final String base = simpleName(model.repositoryBase());
    final EntityModel keyed = model.isChild() ? parent : model;
    final List<Attribute> key = keyed.primaryKey();
    final List<Reference> references = references();
    final String parameters = key.stream().map(attribute -> "final " + attribute.field().asType() + " "
                                                            + attribute.name())
                                  .collect(Collectors.joining(", "));
    final String condition = key.stream().map(attribute -> keyed.metamodel() + "." + attribute.constant() + ".eq("
                                                           + attribute.name()
                                                           + (attribute.identifier() ? ".value()" : "") + ")")
                                .collect(Collectors.joining(".and(")) + ")".repeat(key.size() - 1);
    final String keyDoc = key.stream().map(attribute -> "   * @param " + attribute.name() + " the attribute "
                                                         + attribute.name() + " of the primary key.\n")
                             .collect(Collectors.joining());
    final String optional = "java.util.Optional<" + entity + ">";
    return packageDeclaration(model.repositoryBase())
           + "/**\n * The generated base of {@link " + model.repository().getQualifiedName() + "}, the repository of"
           + " {@link " + entity + "}: the only place where the\n * entity is built from the database. Generated by"
           + " vORM, never edited.\n */\n" + GENERATED
           + "public abstract class " + base + " extends ch.varani.vorm.EntityRepository<" + entity + "> {\n\n"
           + "  /**\n   * Creates the repository.\n   *\n   * @param persistenceContext the access to the database.\n"
           + references.stream().map(reference -> "   * @param " + parameter(reference) + " the repository of {@link "
                                                  + reference.entity().getQualifiedName() + "}.\n")
                       .collect(Collectors.joining())
           + "   */\n  protected " + base + "(final ch.varani.vorm.PersistenceContext persistenceContext"
           + references.stream().map(reference -> ",\n      final " + reference.repository().getQualifiedName() + " "
                                                  + parameter(reference))
                       .collect(Collectors.joining())
           + ") {\n    super(persistenceContext, " + model.metamodel() + ".MAPPING, ch.varani.vorm.Finders.none()"
           + references.stream().map(reference -> "\n        .with(" + reference.entity().getQualifiedName()
                                                  + CLASS_ARGUMENT + parameter(reference) + "::findById)")
                       .collect(Collectors.joining())
           + ");\n  }\n\n"
           + "  /**\n   * Finds the entity of a primary key.\n   *\n" + keyDoc
           + "   * @return the entity, or nothing if no row has this key.\n   */\n"
           + "  public final " + optional + " findById(" + parameters + ") {\n"
           + "    return findOne(" + condition + ");\n  }\n\n"
           + "  /**\n   * Finds the entity of a primary key, inside the transaction of the caller.\n   *\n"
           + "   * @param dslContext the {@link org.jooq.DSLContext} of the transaction.\n" + keyDoc
           + "   * @return the entity, or nothing if no row has this key.\n   */\n"
           + "  protected final " + optional + " findById(final org.jooq.DSLContext dslContext, " + parameters + ") {\n"
           + "    return findOne(dslContext, " + condition + ");\n  }\n\n"
           + typeChange() + "}\n";
  }

  /**
   * Writes the change of subtype of an entity of an inheritance group, into the entity of the repository: the rows of
   * the children of the root are deleted, then the new entity, built from the former one, is persisted with the same
   * identifier, in one transaction; the deferred triggers of the group check the result at the commit.
   *
   * @return the source of the two {@code changeType}, or nothing for an entity of no inheritance group.
   */
  private String typeChange() {
    final EntityModel root = model.isChild() ? parent : model;
    if (root.children().isEmpty()) {
      return "";
    }
    return """
          /**
           * Changes the type of an entity of the inheritance group of {@link %1$s} into {@link %2$s}, in a
           * transaction of its own: the rows of its former children are deleted, then the entity of the new type is
           * persisted, with the same identifier.
           *
           * @param entity the entity, persisted, of any type of the group.
           * @param into   builds the entity of the new type from the former one, keeping its identifier.
           * @return the entity of the new type, persisted.
           * @throws IllegalArgumentException if the entity is not persisted, or if the new one has another \
        identifier.
           */
          public final %2$s changeType(final %1$s entity,
              final java.util.function.Function<? super %1$s, ? extends %2$s> into) {
            return persistenceContext().produceInTransaction(dslContext -> changeType(dslContext, entity, into));
          }

          /**
           * Changes the type of an entity of the inheritance group of {@link %1$s} into {@link %2$s}, inside the
           * transaction of the caller.
           *
           * @param dslContext the {@link org.jooq.DSLContext} of the transaction.
           * @param entity     the entity, persisted, of any type of the group.
           * @param into       builds the entity of the new type from the former one, keeping its identifier.
           * @return the entity of the new type, persisted.
           * @throws IllegalArgumentException if the entity is not persisted, or if the new one has another \
        identifier.
           */
          protected final %2$s changeType(final org.jooq.DSLContext dslContext, final %1$s entity,
              final java.util.function.Function<? super %1$s, ? extends %2$s> into) {
            final %2$s changed = into.apply(entity);
            final Object identifier = %3$s;
            if (identifier == null || !identifier.equals(%4$s)) {
              throw new IllegalArgumentException("the type of an entity changes only once it is persisted,"
                                                 + " and keeps its identifier");
            }
            %5$s.deleteChildren(dslContext, entity);
            persist(dslContext, changed);
            return changed;
          }

        """.formatted(root.entity().getQualifiedName(), entity, value(root.primaryKey().getFirst()),
                      value(root.primaryKey().getFirst(), "changed"), root.metamodel());
  }

}
