package ch.varani.vorm.schema;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@code SchemaKey} describes a unique key of a table, as an element of {@link SchemaTable#uniqueKeys()}. Generated
 * by vORM, never written by hand.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({})
public @interface SchemaKey {

  /**
   * Gives the name of the constraint.
   *
   * @return the name of the unique constraint in the schema.
   */
  String name();

  /**
   * Gives the columns of the key.
   *
   * @return the names of the columns of the key, in the order of the key.
   */
  String[] columns();

}
