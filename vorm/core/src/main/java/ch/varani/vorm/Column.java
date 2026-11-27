package ch.varani.vorm;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;

/**
 * {@code Column} maps an attribute of an {@link Entity} to a column of its table. The attribute is read and written
 * through its accessors ({@code getX()} or {@code isX()}, and {@code setX(…)}), which the generated metamodel calls:
 * they may not be private.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(FIELD)
public @interface Column {

  /**
   * Gives the column of the attribute, as a constant of the nested class {@code Columns} of the generated jOOQ class
   * of the table ({@code @Column(Columns.ID_CONTAINER_TYPE)}), so that a dropped column no longer compiles.
   *
   * @return the name of the column; empty (the default) for the column named after the attribute, its camelCase
   *     written in snake_case ({@code idContainerType} for {@code ID_CONTAINER_TYPE}).
   */
  String value() default "";

}
