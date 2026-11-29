package models;

import ch.varani.vorm.Id;
import jupiter.J5WithApplication;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import play.data.validation.ValidationError;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the behaviour of the models that needs no database row: the validation and the accessors of the tokens of
 * BrickLink, BrickSet and Rebrickable and of {@link LockerSize}, and the identity of an {@link Account}
 * ({@code equals}, {@code hashCode}, {@code toString}, its colours source). The models create their lazy loaders
 * through the repositories of the shared Play application ({@link J5WithApplication}); nothing is read or written.
 */
@DisplayName("Models behaviour")
class ModelsBehaviourTest extends J5WithApplication {

  /** An identifier of the tests. */
  private static final long ID = 42L;
  /** Another identifier of the tests. */
  private static final long OTHER_ID = 43L;
  /** A date of validity of the tests. */
  private static final LocalDate VALID_UNTIL = LocalDate.of(2027, 1, 31);
  /** A dimension of the tests. */
  private static final double DIMENSION = 3.5;

  /**
   * Lists the fields of the errors.
   *
   * @param errors the errors.
   *
   * @return the field of each error, in order.
   */
  private static List<String> fields(final List<ValidationError> errors) {
    return errors.stream().map(ValidationError::key).toList();
  }

  /** BrickLink tokens require their four values, and keep what they are given. */
  @Test
  @DisplayName("BrickLink tokens: validation and accessors")
  void testBrickLinkTokens() {
    final BrickLinkTokens tokens = new BrickLinkTokens(new Account().setId(ID), " ", null, "", null);
    assertEquals(List.of("consumerKey", "consumerSecret", "tokenValue", "tokenSecret"), fields(tokens.validate(null)));

    tokens.setIdAccount(ID).setConsumerKey("ck").setConsumerSecret("cs").setTokenValue("tv").setTokenSecret("ts")
          .setValidUntil(VALID_UNTIL);
    assertTrue(tokens.validate(null).isEmpty());
    assertEquals(List.of("ck", "cs", "tv", "ts"),
                 List.of(tokens.getConsumerKey(), tokens.getConsumerSecret(), tokens.getTokenValue(),
                         tokens.getTokenSecret()));
    assertEquals(VALID_UNTIL, tokens.getValidUntil());
  }

  /** BrickSet tokens require their three values, and keep what they are given. */
  @Test
  @DisplayName("BrickSet tokens: validation and accessors")
  void testBrickSetTokens() {
    final BrickSetTokens tokens = new BrickSetTokens(new Account().setId(ID), null, " ", null);
    assertEquals(List.of("apiKey", "username", "password"), fields(tokens.validate(null)));

    tokens.setIdAccount(ID).setApiKey("key").setUsername("user").setPassword("secret");
    assertTrue(tokens.validate(null).isEmpty());
    assertEquals(List.of("key", "user", "secret"),
                 List.of(tokens.getApiKey(), tokens.getUsername(), tokens.getPassword()));
  }

  /** The Rebrickable key is required, and kept with its validity. */
  @Test
  @DisplayName("Rebrickable tokens: validation and accessors")
  void testRebrickableTokens() {
    final RebrickableTokens tokens = new RebrickableTokens(new Account().setId(ID), "");
    assertEquals(List.of("key"), fields(tokens.validate(null)));

    tokens.setIdAccount(ID).setKey("rebrickable").setValidUntil(VALID_UNTIL);
    assertTrue(tokens.validate(null).isEmpty());
    assertEquals("rebrickable", tokens.getKey());
    assertEquals(VALID_UNTIL, tokens.getValidUntil());
  }

  /** A locker size keeps its name and dimensions. */
  @Test
  @DisplayName("Locker size: accessors")
  void testLockerSize() {
    final LockerSize size = new LockerSize("small", 1.0, 1.0, 1.0);
    size.setName("drawer");
    size.setWidth(DIMENSION);
    size.setLength(DIMENSION);
    size.setHeight(DIMENSION);
    assertEquals("drawer", size.getName());
    assertEquals(List.of(DIMENSION, DIMENSION, DIMENSION), List.of(size.getWidth(), size.getLength(),
                                                                   size.getHeight()));
  }

  /**
   * Persisted accounts are equal by identifier; new ones by names and e-mail address; equal accounts have the same
   * hash code.
   */
  @Test
  @DisplayName("Account: equality and hash code")
  void testAccountEquality() {
    final Account first = new Account("Ada", "Lovelace", "ada@example.org", null).setId(ID);
    final Account same = new Account("Other", "Name", "other@example.org", null).setId(ID);
    final Account other = new Account("Ada", "Lovelace", "ada@example.org", null).setId(OTHER_ID);
    final Account newOne = new Account("Ada", "Lovelace", "ada@example.org", null);
    final Account newTwin = new Account("Ada", "Lovelace", "ada@example.org", null);

    assertEquals(first, same);
    assertEquals(first.hashCode(), same.hashCode());
    assertNotEquals(first, other);
    assertNotEquals(first, newOne);
    assertNotEquals(newOne, first);
    assertEquals(newOne, newTwin);
    assertEquals(newOne.hashCode(), newTwin.hashCode());
    assertNotEquals(null, first);
    assertNotEquals("an account", first);
  }

  /** The description of an account names it, with its administrator and lock flags. */
  @Test
  @DisplayName("Account: description")
  void testAccountToString() {
    final Account account = new Account("Ada", "Lovelace", "ada@example.org", null, true).setLocked(false);
    assertEquals("Ada Lovelace <ada@example.org> (administrator = true, locked = false)", account.toString());
  }

  /**
   * The colours source an account prefers is the one it is given, and none (the default source of the application)
   * without identifier.
   */
  @Test
  @DisplayName("Account: colours source")
  void testAccountColorsSource() {
    final ColorsSource source = new ColorsSource(ID, "BrickLink", "https://www.bricklink.com");
    final Account account = new Account("Ada", "Lovelace", "ada@example.org", null).setColorSource(source);
    assertEquals(ID, account.getIdColorSource());
    assertEquals(Optional.of(source), account.getColorsSource());
    assertFalse(new Account().setIdColorSource(null).getColorsSource().isPresent());
  }

  /** A new account, not persisted, has no colours source and no token: empty, never {@code null}. */
  @Test
  @DisplayName("Account: a new account has empty optional values")
  void testNewAccountOptionals() {
    final Account account = new Account();
    assertEquals(Optional.empty(), account.getColorsSource());
    assertEquals(Optional.empty(), account.getBrickLinkTokens());
    assertEquals(Optional.empty(), account.getBrickSetTokens());
    assertEquals(Optional.empty(), account.getRebrickableTokens());
  }

  /** A context without connection, enough to create the records of the models. */
  private static final DSLContext OFFLINE = DSL.using(SQLDialect.POSTGRES);

  /** Each value of the tokens is required whether it is missing or blank. */
  @Test
  @DisplayName("Tokens: missing and blank values are both required")
  void testTokensMissingOrBlank() {
    assertEquals(List.of("consumerKey", "consumerSecret", "tokenValue", "tokenSecret"),
                 fields(new BrickLinkTokens(new Account().setId(ID), null, " ", null, " ").validate(null)));
    assertEquals(List.of("apiKey", "username", "password"),
                 fields(new BrickSetTokens(new Account().setId(ID), " ", null, " ").validate(null)));
    assertEquals(List.of("key"), fields(new RebrickableTokens(new Account().setId(ID), null).validate(null)));
  }

  /** The tokens are deleted through the record of their account. */
  @Test
  @DisplayName("Tokens: deletion records")
  void testTokensDeletionRecords() {
    assertEquals(ID, new BrickLinkTokens(new Account().setId(ID), "ck", "cs", "tv", "ts")
        .createDeletionRecord(OFFLINE).getIdAccount());
    assertEquals(ID, new BrickSetTokens(new Account().setId(ID), "key", "user", "secret")
        .createDeletionRecord(OFFLINE).getIdAccount());
  }

  /** The administrator and locked-account rows are written and deleted through the record of their account. */
  @Test
  @DisplayName("Administrator and locked account: records")
  void testAccountRoleRecords() {
    final Administrator administrator = new Administrator(ID);
    assertEquals(ID, administrator.createRecord1(OFFLINE).getIdAccount());
    assertEquals(ID, administrator.createDeletionRecord(OFFLINE).getIdAccount());
    administrator.refresh1(administrator.createRecord1(OFFLINE));

    final LockedAccount lockedAccount = new LockedAccount(ID);
    assertEquals(ID, lockedAccount.createRecord1(OFFLINE).getIdAccount());
    assertEquals(ID, lockedAccount.createDeletionRecord(OFFLINE).getIdAccount());
    lockedAccount.refresh1(lockedAccount.createRecord1(OFFLINE));
  }

  /**
   * A colours source requires its name and URL, missing or blank, and keeps its identifier (its record is written by
   * its metamodel, generated by vORM and tested with the processor).
   */
  @Test
  @DisplayName("Colours source: validation and identifier")
  void testColorsSourceRecord() {
    assertEquals(List.of("name", "url"), fields(new ColorsSource(ID, null, " ").validate(null)));
    assertEquals(List.of("name", "url"), fields(new ColorsSource(ID, " ", null).validate(null)));

    final ColorsSource source = new ColorsSource(ID, "BrickLink", "https://www.bricklink.com").setId(Id.of(OTHER_ID));
    assertEquals(List.of(Id.of(OTHER_ID), "BrickLink", "https://www.bricklink.com"),
                 List.of(source.getId(), source.getName(), source.getUrl()));
    source.setId(Id.of(ID));
    assertEquals(Id.of(ID), source.getId());
  }

  /** An account compares itself with nothing, another type, and new accounts differing by one value. */
  @Test
  @DisplayName("Account: inequality")
  void testAccountInequality() {
    final Account account = new Account("Ada", "Lovelace", "ada@example.org", null);

    assertNotEquals(account, null);
    assertNotEquals(account, "an account");
    assertNotEquals(account, new Account("Grace", "Lovelace", "ada@example.org", null));
    assertNotEquals(account, new Account("Ada", "Hopper", "ada@example.org", null));
    assertNotEquals(account, new Account("Ada", "Lovelace", "grace@example.org", null));
  }

  /** A blank password is refused, and a missing clear password leaves the password unset. */
  @Test
  @DisplayName("Account: blank and missing passwords")
  void testAccountPasswords() {
    final Account account = new Account("Ada", "Lovelace", "ada@example.org", null).setPassword(" ");
    assertTrue(fields(account.validate(null)).contains("password"));

    assertEquals(" ", account.setClearPassword(null).getPassword());
  }

  /** A new account is neither locked nor an administrator, and says so once read. */
  @Test
  @DisplayName("Account: roles of a new account")
  void testNewAccountRoles() {
    final Account account = new Account();
    assertEquals(Optional.of(false), account.isLockedOptional());
    assertEquals(Optional.of(false), account.isAdministratorOptional());
  }

  /** Two lockers are equal by identifier, container, size and position, and differ by any of them. */
  @Test
  @DisplayName("Locker: equality")
  void testLockerEquality() {
    final Locker locker = new Locker(ID, ID, ID, (short) 1);

    assertEquals(locker, locker);
    assertEquals(locker, new Locker(ID, ID, ID, (short) 1));
    assertEquals(locker.hashCode(), new Locker(ID, ID, ID, (short) 1).hashCode());
    assertNotEquals(locker, "a locker");
    assertNotEquals(locker, new Locker(OTHER_ID, ID, ID, (short) 1));
    assertNotEquals(locker, new Locker(ID, OTHER_ID, ID, (short) 1));
    assertNotEquals(locker, new Locker(ID, ID, OTHER_ID, (short) 1));
    assertNotEquals(locker, new Locker(ID, ID, ID, (short) 2));
  }

  /** A locker keeps the container its container gives it. */
  @Test
  @DisplayName("Locker: container")
  void testLockerContainer() {
    final Locker locker = new Locker();
    assertNull(locker.getIdContainer());
    locker.setIdContainer(ID);
    assertEquals(ID, locker.getIdContainer());
  }

  /** The identifier of a container type is kept once the database generated it. */
  @Test
  @DisplayName("Container type: identifier")
  void testContainerTypeIdentifier() {
    final ContainerType type = new ContainerType("drawers", (short) 1, (short) 2, "%d");
    type.setId(Id.of(ID));
    assertEquals(Id.of(ID), type.getId());
  }

  /**
   * A container without type is refused; its type, given by identifier or by instance, is kept; its lockers default to
   * none; a private container keeps its account.
   */
  @Test
  @DisplayName("Container: type, lockers and account")
  void testContainerAccessors() {
    final ContainerType newType = new ContainerType("drawers", (short) 1, (short) 2, "%d");
    final SharedContainer shared = new SharedContainer(newType);
    assertEquals(List.of("idContainerType"), fields(shared.validate(null)));

    assertNull(shared.getContainerType());
    assertNull(shared.getIdContainerType());

    shared.setIdContainerType(ID);
    assertEquals(ID, shared.getIdContainerType());
    final ContainerType type = new ContainerType(OTHER_ID, "boxes", (short) 1, (short) 2, "%d");
    shared.setContainerType(type);
    assertEquals(OTHER_ID, shared.getIdContainerType());
    assertEquals(type, shared.getContainerType());
    assertNull(shared.setIdContainerType(null).getIdContainerType());
    assertTrue(shared.setLockers(null).getLockers().isEmpty());

    assertEquals(Id.of(ID), new SharedContainer(ID, OTHER_ID).getId());
    final PrivateContainer privateContainer = new PrivateContainer(ID, OTHER_ID, List.of(), ID);
    assertEquals(OTHER_ID, privateContainer.setIdAccount(OTHER_ID).getIdAccount());
  }

}
