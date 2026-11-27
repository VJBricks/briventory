package ch.varani.vorm;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;

/**
 * {@code PrimaryKey} marks an attribute mapped by {@link Column} as a column of the primary key of the table. The
 * attributes so marked cover exactly the primary key. A primary key of one {@code bigint} column is typically an
 * {@link Id} of the entity.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(FIELD)
public @interface PrimaryKey {
}
