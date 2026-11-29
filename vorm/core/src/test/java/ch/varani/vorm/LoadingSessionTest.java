package ch.varani.vorm;

import org.jooq.DSLContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of {@link LoadingSession} and {@link Finders}: the rows of a session referring to the same entity share
 * one reference, loaded once by the finder of the entity; a {@code NULL} key gives no reference; an entity without
 * finder is refused. The default methods of {@link PersistenceListener} write nothing. No dependency: the finders are
 * lambdas.
 */
@DisplayName("LoadingSession")
class LoadingSessionTest {

  /** A value of identifier. */
  private static final long FIRST = 1L;

  /** Another value of identifier. */
  private static final long SECOND = 2L;

  /** The identifiers loaded by the finder of the tests. */
  private final List<Id<String>> loads = new ArrayList<>();

  /** The session of the tests, whose finder loads strings. */
  private final LoadingSession session = new LoadingSession(Finders.none().with(String.class, id -> {
    loads.add(id);
    return Optional.of("entity " + id);
  }));

  /** The references to the same entity are one reference, loaded once; another entity has its own. */
  @Test
  @DisplayName("shares the references to the same entity")
  void sharesReferences() {
    final Ref<String> first = session.ref(String.class, FIRST);

    assertThat(session.ref(String.class, FIRST)).isSameAs(first);
    assertThat(session.ref(String.class, SECOND)).isNotSameAs(first);
    assertThat(first.get()).isEqualTo("entity 1");
    assertThat(session.ref(String.class, FIRST).get()).isEqualTo("entity 1");
    assertThat(loads).containsExactly(Id.of(FIRST));
  }

  /** A {@code NULL} key gives no reference, and an empty optional reference. */
  @Test
  @DisplayName("gives no reference for a NULL key")
  void nullKey() {
    assertThat(session.ref(String.class, null)).isNull();
    assertThat(session.optionalRef(String.class, null)).isEqualTo(OptionalRef.empty());
  }

  /** A nullable key gives the optional reference of the shared reference. */
  @Test
  @DisplayName("gives the optional reference of a key")
  void optionalKey() {
    assertThat(session.optionalRef(String.class, FIRST).ref()).containsSame(session.ref(String.class, FIRST));
  }

  /** An entity without finder is refused: its repository was not given to the repository reading it. */
  @Test
  @DisplayName("refuses an entity without finder")
  void entityWithoutFinder() {
    assertThatThrownBy(() -> session.ref(Integer.class, FIRST))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("no finder loads java.lang.Integer: its repository is not given");
  }

  /** The default methods of a {@link PersistenceListener} do nothing, the database left untouched. */
  @Test
  @DisplayName("lets a listener ignore the events")
  void listenerDefaults() {
    final PersistenceListener listener = new PersistenceListener() { };
    final DSLContext dslContext = null;

    listener.afterPersist(dslContext);
    listener.beforeDelete(dslContext);

    assertThat(loads).isEmpty();
  }

}
