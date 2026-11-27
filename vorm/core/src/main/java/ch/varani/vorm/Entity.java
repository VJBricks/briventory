package ch.varani.vorm;

import org.jooq.Table;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;

/**
 * {@code Entity} declares a model mapped to a table: its attributes annotated {@link Column} are columns of the table,
 * those also annotated {@link PrimaryKey} its primary key.
 *
 * <p>The annotation processor of vORM checks the model against the schema annotations of the generated jOOQ class of
 * the table, and generates, in the package of the model, its metamodel {@code <Model>_} (a field of the table per
 * attribute, and the {@link EntityMapping}), and, in the package of the repository, the base
 * {@code <Repository>Base} that the repository extends (<em>Generation Gap</em>): the only place where the model is
 * built from the database.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(TYPE)
public @interface Entity {

  /**
   * Gives the table of the model.
   *
   * @return the generated jOOQ class of the table.
   */
  Class<? extends Table<?>> value();

  /**
   * Gives the repository of the model, the only one creating it.
   *
   * @return the class of the repository, which extends the generated {@code <Repository>Base}.
   */
  Class<?> repository();

}
