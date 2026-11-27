package ch.varani.vorm.schema;

/**
 * {@code ReferentialAction} is the action of a foreign key when the row it references is deleted or its key updated
 * ({@code ON DELETE} / {@code ON UPDATE}). Its constants have the names of those of jOOQ ({@code QOM.ForeignKeyRule}),
 * from which the generator of vORM maps them.
 */
public enum ReferentialAction {

  /** The referencing rows are deleted (or their keys updated) with the referenced row. */
  CASCADE,

  /** The referencing columns are set to {@code NULL}. */
  SET_NULL,

  /** The referencing columns are set to their default values. */
  SET_DEFAULT,

  /** The deletion or update is refused at once, even in a deferred constraint. */
  RESTRICT,

  /** The deletion or update is refused if referencing rows remain when the constraint is checked (the default). */
  NO_ACTION

}
