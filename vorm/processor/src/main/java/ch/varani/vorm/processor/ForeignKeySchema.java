package ch.varani.vorm.processor;

import java.util.List;

import javax.lang.model.element.TypeElement;

/**
 * {@code ForeignKeySchema} is a foreign key of a table, as {@code @SchemaForeignKey} describes it on the generated
 * jOOQ class of the table.
 *
 * @param columns           the names of its columns, in the order of the key.
 * @param references        the generated jOOQ class of the table it references.
 * @param referencedColumns the names of the columns it references, in the same order.
 * @param onDelete          the name of the action of a deletion of the referenced row ({@code CASCADE}…).
 */
record ForeignKeySchema(List<String> columns, TypeElement references, List<String> referencedColumns,
                        String onDelete) {
}
