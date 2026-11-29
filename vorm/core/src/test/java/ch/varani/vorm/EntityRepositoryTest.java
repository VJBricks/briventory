package ch.varani.vorm;

import ch.varani.vorm.ItemTable.ItemRecord;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SelectJoinStep;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import static ch.varani.vorm.ItemTable.ITEM;
import static ch.varani.vorm.ItemTable.SCHEMA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests of {@link EntityRepository}: an entity is read, persisted (inserted, then updated), refused when
 * it finds errors in itself, and deleted, in the table {@link ItemTable} of a schema created for the test.
 *
 * <p>The mapping is written by hand, as the annotation processor would generate it: the note, a column with a
 * default value, is left to the database while the attribute is {@code null}. Two entities share the table: the
 * {@link Validatable} {@link Item}, which refuses a blank name, and {@link Tag}, which validates nothing.
 *
 * <p>It needs a PostgreSQL where the user may create schemas, given by {@code VORM_TEST_DB_URL},
 * {@code VORM_TEST_DB_USER} and {@code VORM_TEST_DB_PASSWORD} (set by the build). The schema is dropped at the end.
 */
@DisplayName("EntityRepository")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntityRepositoryTest {

  /** The default value of the note. */
  private static final String DEFAULT_NOTE = "none";

  /** The connection of the tests. */
  private Connection connection;

  /** The access to the database of the tests. */
  private PersistenceContext context;

  /** The repository of the items. */
  private ItemRepository items;

  /** The repository of the tags. */
  private TagRepository tags;

  /**
   * Opens the connection, creates the schema of the test and its repositories.
   *
   * @throws SQLException if the database cannot be reached.
   */
  @BeforeAll
  void createSchema() throws SQLException {
    connection = DriverManager.getConnection(System.getenv("VORM_TEST_DB_URL"), System.getenv("VORM_TEST_DB_USER"),
                                             System.getenv("VORM_TEST_DB_PASSWORD"));
    final DSLContext dslContext = DSL.using(connection);
    dslContext.execute("create schema " + SCHEMA);
    dslContext.execute("create table " + SCHEMA + ".item (id bigserial primary key, name text not null, "
                           + "note text not null default '" + DEFAULT_NOTE + "')");
    context = new JdbcContext(dslContext);
    items = new ItemRepository(context);
    tags = new TagRepository(context);
  }

  /**
   * Drops the schema of the test and closes the connection.
   *
   * @throws SQLException if the connection cannot be closed.
   */
  @AfterAll
  void dropSchema() throws SQLException {
    DSL.using(connection).execute("drop schema " + SCHEMA + " cascade");
    connection.close();
  }

  /** A new item is inserted, receives its identifier, and its note is left to the default of the database. */
  @Test
  @DisplayName("inserts a new entity")
  void insertsANewEntity() {
    final Item item = new Item(null, unique(), null);

    items.persist(item);

    assertThat(item.id).isNotNull();
    assertThat(items.byName(item.name)).map(found -> found.note).contains(DEFAULT_NOTE);
    assertThat(items.has(item.name)).isTrue();
  }

  /** A persisted item, changed and persisted again, updates its row: no other row is inserted. */
  @Test
  @DisplayName("updates a persisted entity")
  void updatesAPersistedEntity() {
    final Item item = new Item(null, unique(), "first");
    items.persist(item);
    final Id<Item> id = item.id;
    item.note = "second";

    items.persist(item);

    assertThat(item.id).isEqualTo(id);
    assertThat(items.byName(item.name)).map(found -> found.note).contains("second");
    assertThat(items.findAll()).filteredOn(found -> found.name.equals(item.name)).hasSize(1);
  }

  /** An item with a blank name is refused with its errors, and nothing is written. */
  @Test
  @DisplayName("refuses an entity finding errors in itself")
  void refusesAnInvalidEntity() {
    final Item item = new Item(null, " ", null);

    assertThatThrownBy(() -> items.persist(item)).isInstanceOfSatisfying(
        ValidationException.class, exception -> assertThat(exception.getErrors()).isEqualTo(List.of("name")));
    assertThat(item.id).isNull();
    assertThat(items.has(" ")).isFalse();
  }

  /** A tag, which validates nothing, is persisted whatever its name. */
  @Test
  @DisplayName("persists an entity that does not validate")
  void persistsAnEntityThatDoesNotValidate() {
    final Tag tag = new Tag(null, unique());

    tags.persist(tag);

    assertThat(tags.findAll()).anyMatch(found -> found.id.equals(tag.id) && found.name.equals(tag.name));
  }

  /**
   * A {@link PersistenceListener} is told in the transaction of the write: after its row is written, before it is
   * deleted.
   */
  @Test
  @DisplayName("tells a listener after persisting and before deleting")
  void tellsAListener() {
    final Tag tag = new Tag(null, unique());

    tags.persist(tag);
    tags.delete(tag);

    assertThat(tag.events).containsExactly("persisted:1", "deleting:1");
  }

  /** A deleted item is no longer found. */
  @Test
  @DisplayName("deletes an entity")
  void deletesAnEntity() {
    final Item item = new Item(null, unique(), null);
    items.persist(item);

    items.delete(item);

    assertThat(items.byName(item.name)).isEmpty();
    assertThat(items.has(item.name)).isFalse();
  }

  /** A query of the repository gives the entities it selects, in its order. */
  @Test
  @DisplayName("fetches the entities of a query")
  void fetchesTheEntitiesOfAQuery() {
    final String prefix = unique();
    items.persist(new Item(null, prefix + "b", null));
    items.persist(new Item(null, prefix + "a", null));

    assertThat(items.startingWith(prefix)).extracting(item -> item.name).containsExactly(prefix + "a", prefix + "b");
  }

  /** The repository gives its access to the database to the work that is not a query of its entity. */
  @Test
  @DisplayName("gives its access to the database")
  void givesItsAccessToTheDatabase() {
    assertThat(items.context()).isSameAs(context);
  }

  /**
   * Gives a name used by no other test.
   *
   * @return a unique name.
   */
  private static String unique() {
    return UUID.randomUUID().toString();
  }

  // *******************************************************************************************************************
  // Entities, mappings and repositories of the test
  // *******************************************************************************************************************

  /** {@code JdbcContext} runs the work of the repositories on the connection of the tests. */
  private static final class JdbcContext implements PersistenceContext {

    /** The {@link DSLContext} of the connection. */
    private final DSLContext dslContext;

    /**
     * Creates the context.
     *
     * @param dslContext the {@link DSLContext} of the connection.
     */
    JdbcContext(final DSLContext dslContext) {
      this.dslContext = dslContext;
    }

    /** {@inheritDoc} */
    @Override
    public void consumeInTransaction(final Consumer<DSLContext> usingTransaction) {
      dslContext.transaction(configuration -> usingTransaction.accept(configuration.dsl()));
    }

    /** {@inheritDoc} */
    @Override
    public <T> T produceInTransaction(final Function<DSLContext, T> usingTransaction) {
      return dslContext.transactionResult(configuration -> usingTransaction.apply(configuration.dsl()));
    }

    /** {@inheritDoc} */
    @Override
    public <T> T produceInConnection(final Function<DSLContext, T> usingConnection) {
      return usingConnection.apply(dslContext);
    }

  }

  /** {@code Item} is an entity of the table, which refuses a blank name. */
  private static final class Item implements Validatable<String> {

    /** The identifier, {@code null} until persisted. */
    private Id<Item> id;

    /** The name. */
    private final String name;

    /** The note, {@code null} for the default of the database. */
    private String note;

    /**
     * Creates an item.
     *
     * @param id   the identifier, {@code null} for a new item.
     * @param name the name.
     * @param note the note, {@code null} for the default of the database.
     */
    Item(final Id<Item> id, final String name, final String note) {
      this.id = id;
      this.name = name;
      this.note = note;
    }

    /** {@inheritDoc} */
    @Override
    public List<String> validate(final DSLContext dslContext) {
      return name.isBlank() ? List.of("name") : List.of();
    }

  }

  /** {@code ItemMapping} maps an {@link Item}, as the processor would generate it. */
  private static final class ItemMapping implements EntityMapping<Item> {

    /** {@inheritDoc} */
    @Override
    public SelectJoinStep<Record> select(final DSLContext dslContext) {
      return dslContext.select().from(ITEM);
    }

    /** {@inheritDoc} */
    @Override
    public Item map(final Record row, final LoadingSession session) {
      return new Item(Id.of(row.get(ITEM.idField())), row.get(ITEM.nameField()), row.get(ITEM.noteField()));
    }

    /** {@inheritDoc} */
    @Override
    public void persist(final DSLContext dslContext, final Item entity) {
      final ItemRecord row = dslContext.newRecord(ITEM);
      if (entity.id != null) {
        row.set(ITEM.idField(), entity.id.value());
      }
      row.set(ITEM.nameField(), entity.name);
      if (entity.note != null) {
        row.set(ITEM.noteField(), entity.note);
      }
      row.merge();
      entity.id = Id.of(row.get(ITEM.idField()));
    }

    /** {@inheritDoc} */
    @Override
    public void delete(final DSLContext dslContext, final Item entity) {
      dslContext.deleteFrom(ITEM).where(ITEM.idField().eq(entity.id.value())).execute();
    }

  }

  /** {@code ItemRepository} reads and writes the items. */
  private static final class ItemRepository extends EntityRepository<Item> {

    /**
     * Creates the repository.
     *
     * @param context the access to the database.
     */
    ItemRepository(final PersistenceContext context) {
      super(context, new ItemMapping(), Finders.none());
    }

    /**
     * Gives the item of a name.
     *
     * @param name the name.
     * @return the item, if any.
     */
    Optional<Item> byName(final String name) {
      return findOne(ITEM.nameField().eq(name));
    }

    /**
     * Tells whether an item has a name.
     *
     * @param name the name.
     * @return {@code true} if an item has it.
     */
    boolean has(final String name) {
      return exists(ITEM.nameField().eq(name));
    }

    /**
     * Gives the items whose name starts with a prefix, ordered by name.
     *
     * @param prefix the prefix.
     * @return the items.
     */
    List<Item> startingWith(final String prefix) {
      return fetch(dslContext -> dslContext.selectFrom(ITEM).where(ITEM.nameField().startsWith(prefix))
                                           .orderBy(ITEM.nameField()));
    }

    /**
     * Gives the access to the database of the repository.
     *
     * @return the access to the database.
     */
    PersistenceContext context() {
      return persistenceContext();
    }

  }

  /** {@code Tag} is an entity of the table that validates nothing, and records the events of its persistence. */
  private static final class Tag implements PersistenceListener {

    /** The events told to the tag, with the number of tags of its name in the transaction at that moment. */
    private final List<String> events = new ArrayList<>();

    /** The identifier, {@code null} until persisted. */
    private Id<Tag> id;

    /** The name. */
    private final String name;

    /**
     * Creates a tag.
     *
     * @param id   the identifier, {@code null} for a new tag.
     * @param name the name.
     */
    Tag(final Id<Tag> id, final String name) {
      this.id = id;
      this.name = name;
    }

    /** {@inheritDoc} */
    @Override
    public void afterPersist(final DSLContext dslContext) {
      events.add("persisted:" + dslContext.fetchCount(ITEM, ITEM.nameField().eq(name)));
    }

    /** {@inheritDoc} */
    @Override
    public void beforeDelete(final DSLContext dslContext) {
      events.add("deleting:" + dslContext.fetchCount(ITEM, ITEM.nameField().eq(name)));
    }

  }

  /** {@code TagMapping} maps a {@link Tag}, its note left to the database. */
  private static final class TagMapping implements EntityMapping<Tag> {

    /** {@inheritDoc} */
    @Override
    public SelectJoinStep<Record> select(final DSLContext dslContext) {
      return dslContext.select().from(ITEM);
    }

    /** {@inheritDoc} */
    @Override
    public Tag map(final Record row, final LoadingSession session) {
      return new Tag(Id.of(row.get(ITEM.idField())), row.get(ITEM.nameField()));
    }

    /** {@inheritDoc} */
    @Override
    public void persist(final DSLContext dslContext, final Tag entity) {
      final ItemRecord row = dslContext.newRecord(ITEM);
      if (entity.id != null) {
        row.set(ITEM.idField(), entity.id.value());
      }
      row.set(ITEM.nameField(), entity.name);
      row.merge();
      entity.id = Id.of(row.get(ITEM.idField()));
    }

    /** {@inheritDoc} */
    @Override
    public void delete(final DSLContext dslContext, final Tag entity) {
      dslContext.deleteFrom(ITEM).where(ITEM.idField().eq(entity.id.value())).execute();
    }

  }

  /** {@code TagRepository} reads and writes the tags. */
  private static final class TagRepository extends EntityRepository<Tag> {

    /**
     * Creates the repository.
     *
     * @param context the access to the database.
     */
    TagRepository(final PersistenceContext context) {
      super(context, new TagMapping(), Finders.none());
    }

  }

}
