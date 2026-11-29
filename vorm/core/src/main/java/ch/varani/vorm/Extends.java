package ch.varani.vorm;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;

/**
 * {@code Extends} declares an entity as a subtype of another one: its table is a child of the table of the parent in
 * an inheritance group (its primary key is a foreign key to the primary key of the parent, {@code ON DELETE CASCADE}),
 * and its class extends the class of the parent.
 *
 * <p>The children of a parent map one group of its table, whose constraint follows the parent: a <em>partition</em>
 * (exactly one child per parent row) for an {@code abstract sealed} parent, a <em>disjunction</em> (at most one) for a
 * concrete {@code sealed} parent. A child is {@code final}; it inherits the identifier and the attributes of its
 * parent, and declares only the columns of its own table. Reading the parent reads its children (polymorphic reads);
 * persisting a child writes the row of the parent, then its own.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(TYPE)
public @interface Extends {

  /**
   * Gives the parent of the entity.
   *
   * @return the class of the parent entity, which the entity extends.
   */
  Class<?> value();

}
