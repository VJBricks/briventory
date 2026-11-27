package orm;

import ch.varani.vorm.Id;
import database.BriventoryDB;
import jupiter.J5WithApplication;
import models.LockerSize;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import repositories.LockerSizesRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests of the bridge between the former ORM and vORM: the loader that a model of the former ORM
 * ({@link models.Locker}) gets from a repository of vORM reads the model of a key, and, once the model changed, its
 * {@link Action} instances (built by {@link Action#of}) persist it in the transaction of the model holding the loader.
 * The loader of the container types is built the same way.
 * <p>It runs against the PostgreSQL database of the shared Play application ({@link J5WithApplication}); the size it
 * creates has a unique name, and is deleted at the end.</p>
 */
@DisplayName("Bridge between the former ORM and vORM")
class VormBridgeTest extends J5WithApplication {

  /** A dimension of the locker size of the test. */
  private static final double DIMENSION = 2.5;

  /** A loader whose value did not change produces no action; once changed, its actions persist the new value. */
  @Test
  @DisplayName("The loader of a locker size persists the size it changed")
  void lockerSizeLoaderPersistsTheChangedSize() {
    final LockerSizesRepository repository = instanceOf(LockerSizesRepository.class);
    final BriventoryDB briventoryDB = instanceOf(BriventoryDB.class);
    final LockerSize size = new LockerSize("VormBridgeTest " + UUID.randomUUID(), DIMENSION, DIMENSION,
                                           DIMENSION + Math.random());
    repository.persist(size);
    try {
      final ModelLoader<Long, LockerSize> loader = repository.createModelLoader();
      loader.setKey(Id.valueOf(size.getId()));
      assertTrue(briventoryDB.produceInConnection(loader::createActions).isEmpty());
      final String renamed = "VormBridgeTest renamed " + UUID.randomUUID();
      loader.getValue().setName(renamed);

      briventoryDB.consumeInTransaction(
          dslContext -> loader.createActions(dslContext).forEach(action -> action.perform(dslContext)));

      assertEquals(renamed, repository.findById(size.getId()).orElseThrow().getName());
    } finally {
      repository.delete(size);
    }
  }

}
