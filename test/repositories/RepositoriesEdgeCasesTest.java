package repositories;

import database.BriventoryDB;
import jupiter.J5WithApplication;
import models.ColorsSource;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockDataProvider;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import orm.OptionalModelLoader;
import play.db.ConnectionCallable;
import play.db.Database;

import java.sql.SQLException;
import java.util.Optional;

import static jooq.Tables.CONFIGURATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests of the repositories in the states the shared database cannot take: a {@code configuration} table empty or
 * unreadable (the application is then not initialized), and a colours source that does not exist.
 * <p>The states of the configuration are given by a Play {@link Database} mocked with Mockito, whose connections are
 * the {@link MockConnection} of jOOQ answering what each test needs; the colours source is read from the PostgreSQL
 * database of the shared Play application ({@link J5WithApplication}), where it does not exist.</p>
 */
@DisplayName("Repositories: edge cases")
class RepositoriesEdgeCasesTest extends J5WithApplication {

  /** An identifier no row of the database has. */
  private static final long UNKNOWN_ID = -1L;

  /**
   * Builds a {@link ConfigurationRepository} on a database whose queries are answered by the given provider.
   *
   * @param provider the provider of the results of the queries.
   *
   * @return the repository.
   */
  private static ConfigurationRepository configurationOn(final MockDataProvider provider) {
    final Database database = mock(Database.class);
    when(database.withConnection(ArgumentMatchers.<ConnectionCallable<Object>>any())).thenAnswer(
        invocation -> invocation.<ConnectionCallable<Object>>getArgument(0).call(new MockConnection(provider)));
    return new ConfigurationRepository(new BriventoryDB(database));
  }

  /** An empty {@code configuration} table gives no revision: the database is not initialized. */
  @Test
  void emptyConfiguration() {
    final ConfigurationRepository repository = configurationOn(
        context -> new MockResult[]{new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult(CONFIGURATION))});

    assertFalse(repository.isDatabaseInitialized());
  }

  /** A {@code configuration} table that cannot be read gives no revision: the database is not initialized. */
  @Test
  void unreadableConfiguration() {
    final ConfigurationRepository repository = configurationOn(context -> {
      throw new SQLException("unreachable");
    });

    assertFalse(repository.isDatabaseInitialized());
  }

  /** The loader of a colours source that does not exist gives an empty value. */
  @Test
  void unknownColorsSource() {
    final OptionalModelLoader<Long, ColorsSource> loader =
        instanceOf(ColorsSourcesRepository.class).createOptionalModelLoader();
    loader.setKey(UNKNOWN_ID);

    assertEquals(Optional.empty(), loader.getValue());
  }

}
