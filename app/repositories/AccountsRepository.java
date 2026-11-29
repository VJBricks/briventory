package repositories;

import database.BriventoryDB;
import jooq.tables.records.AccountColorSourceRecord;
import jooq.tables.records.AdministratorRecord;
import jooq.tables.records.LockedAccountRecord;
import models.Account;
import org.jooq.DSLContext;
import org.jooq.Select;
import orm.Action;
import orm.DeleteRecordAction;
import orm.PersistRecordAction;
import orm.RecordLoader;
import orm.Repository;
import play.data.validation.ValidationError;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static jooq.Tables.ACCOUNT;
import static jooq.Tables.ACCOUNT_COLOR_SOURCE;
import static jooq.Tables.ADMINISTRATOR;
import static jooq.Tables.LOCKED_ACCOUNT;

/**
 * The {@code ActorsRepository} handle all database actions on the following tables: {@link jooq.tables.Account},
 * {@link jooq.tables.Administrator} and {@link jooq.tables.LockedAccount}.
 */
@Singleton
public final class AccountsRepository extends Repository<Account> {

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new {@link AccountsRepository} using injection.
   *
   * @param briventoryDB the {@link BriventoryDB} instance.
   */
  @Inject
  public AccountsRepository(final BriventoryDB briventoryDB) {
    super(briventoryDB);
  }

  // *******************************************************************************************************************
  // Storage & Deletion
  // *******************************************************************************************************************

  /**
   * Persists the provided {@link Account} into the database.
   *
   * @param account the {@link Account} to persist.
   */
  public void persist(final Account account) {
    super.persist(account);
  }

  /**
   * Deletes the provided {@link Account} from the database.
   *
   * @param account the {@link Account} to delete.
   */
  public void delete(final Account account) {
    deleteInTransaction(account);
  }

  /**
   * Deletes the provided {@link Account} instances from the database, in a single transaction: if one of them cannot
   * be deleted, none is.
   *
   * @param accounts the {@link List} of {@link Account} instances to delete.
   */
  public void delete(final List<Account> accounts) {
    deleteAllInTransaction(accounts);
  }

  // *******************************************************************************************************************
  // Preferred Source of Colours Matters
  // *******************************************************************************************************************

  /**
   * Creates the {@link RecordLoader} of the identifier of the source of colours an account prefers, the deported
   * attribute {@code account_color_source}: {@code null} when the account has none, and uses the default source of
   * the application. On persistence, the row is merged when the account has a source, deleted otherwise.
   *
   * @param account the {@link Account} concerned.
   *
   * @return a {@link RecordLoader}.
   */
  public RecordLoader<Account, Long> createColorSourceLoader(final Account account) {
    return createRecordLoader(account,
                              (dslContext, a) -> dslContext.select(ACCOUNT_COLOR_SOURCE.ID_COLOR_SOURCE)
                                                           .from(ACCOUNT_COLOR_SOURCE)
                                                           .where(ACCOUNT_COLOR_SOURCE.ID_ACCOUNT.eq(a.getId()))
                                                           .fetchOne(ACCOUNT_COLOR_SOURCE.ID_COLOR_SOURCE),
                              (dslContext, a, idColorSource) -> {
                                final AccountColorSourceRecord accountColorSourceRecord =
                                    dslContext.newRecord(ACCOUNT_COLOR_SOURCE)
                                              .setIdAccount(a.getId())
                                              .setIdColorSource(idColorSource);
                                final Action action;
                                if (idColorSource == null) {
                                  action = new DeleteRecordAction<>(accountColorSourceRecord);
                                } else {
                                  action = new PersistRecordAction<>(accountColorSourceRecord);
                                }
                                return Collections.singletonList(action);
                              });
  }

  // *******************************************************************************************************************
  // Locked Users Matters
  // *******************************************************************************************************************

  /**
   * Creates the {@link RecordLoader} that will handle the locked state of an account.
   *
   * @param account the {@link Account} concerned.
   *
   * @return a {@link RecordLoader}.
   */
  public RecordLoader<Account, Boolean> createLockedAccountLoader(final Account account) {
    return createRecordLoader(account,
                              (dslContext, a) -> exists(dslContext, isLocked(dslContext, account)),
                              (dslContext, a, isLocked) -> {
                                final LockedAccountRecord lockedAccountRecord = dslContext.newRecord(LOCKED_ACCOUNT)
                                                                                          .setIdAccount(a.getId());
                                Action action;
                                if (Boolean.TRUE.equals(isLocked)) {
                                  action = new PersistRecordAction<>(lockedAccountRecord);
                                } else {
                                  action = new DeleteRecordAction<>(lockedAccountRecord);
                                }
                                return Collections.singletonList(action);
                              });
  }

  /**
   * Checks into the database, if the provided {@link Account} is locked.
   *
   * @param dslContext the {@link DSLContext}.
   * @param account the {@link Account} concerned.
   *
   * @return {@code true} if the {@link Account} is locked, otherwise {@code false}.
   */
  private Select<?> isLocked(final DSLContext dslContext, final Account account) {
    return dslContext.selectFrom(LOCKED_ACCOUNT)
                     .where(LOCKED_ACCOUNT.ID_ACCOUNT.eq(account.getId()));
  }

  /**
   * Checks into the database, if the provided {@link Account} is locked.
   *
   * @param account the {@link Account} concerned.
   *
   * @return {@code true} if the {@link Account} is locked, otherwise {@code false}.
   */
  public boolean isLocked(final Account account) {
    return exists(dslContext -> isLocked(dslContext, account));
  }

  /** @return a {@link List} containing all locked accounts. */
  public List<Account> getLockedAccounts() {
    return fetch(Account.ACCOUNT_MAPPER,
                 dslContext ->
                     dslContext.select(ACCOUNT.asterisk())
                               .from(ACCOUNT)
                               .innerJoin(LOCKED_ACCOUNT).on(ACCOUNT.ID.eq(LOCKED_ACCOUNT.ID_ACCOUNT))
                               .coerce(ACCOUNT));
  }

  // *******************************************************************************************************************
  // Administrator Matters
  // *******************************************************************************************************************

  /**
   * Creates the {@link RecordLoader} that will handle the locked state of an account.
   *
   * @param account the {@link Account} concerned.
   *
   * @return a {@link RecordLoader}.
   */
  public RecordLoader<Account, Boolean> createAdministratorLoader(final Account account) {
    return createRecordLoader(account,
                              (dslContext, a) -> exists(dslContext, isAdministrator(dslContext, a)),
                              (dslContext, a, isAdministrator) -> {
                                final AdministratorRecord administratorRecord = dslContext.newRecord(ADMINISTRATOR)
                                                                                          .setIdAccount(a.getId());
                                Action action;
                                if (Boolean.TRUE.equals(isAdministrator)) {
                                  action = new PersistRecordAction<>(administratorRecord);
                                } else {
                                  action = new DeleteRecordAction<>(administratorRecord);
                                }
                                return Collections.singletonList(action);
                              });
  }

  /**
   * Checks into the database, if the provided {@link Account} has administrator rights.
   *
   * @param dslContext the {@link DSLContext}.
   * @param account the {@link Account} concerned.
   *
   * @return {@code true} if the {@link Account} is locked, otherwise {@code false}.
   */
  private Select<?> isAdministrator(final DSLContext dslContext, final Account account) {
    return dslContext.selectFrom(ADMINISTRATOR)
                     .where(ADMINISTRATOR.ID_ACCOUNT.eq(account.getId()));
  }

  /**
   * Checks into the database if the provided {@link Account} has administrator rights.
   *
   * @param account the {@link Account} concerned.
   *
   * @return {@code true} if the {@link Account} has administrator rights, otherwise {@code false}.
   */
  public boolean isAdministrator(final Account account) {
    return exists(dslContext -> isAdministrator(dslContext, account));
  }

  /** @return a {@link List} containing all administrators. */
  public List<Account> getAdministrators() {
    return fetch(Account.ACCOUNT_MAPPER,
                 dslContext ->
                     dslContext.select(ACCOUNT.asterisk())
                               .from(ACCOUNT)
                               .innerJoin(ADMINISTRATOR).on(ACCOUNT.ID.eq(ADMINISTRATOR.ID_ACCOUNT))
                               .coerce(ACCOUNT));
  }

  /**
   * Queries the database to find out if the account is an active administrator, and is the last one.
   *
   * @param account the {@link Account} to check with.
   *
   * @return {@code true} the {@link Account} is the last active administrator, otherwise {@code false}.
   */
  public boolean isLastActiveAdministrator(final Account account) {
    // The last one when no other active administrator exists (the query looks for the others).
    return !exists(dslContext ->
                      dslContext.select(ADMINISTRATOR.asterisk())
                                .from(ADMINISTRATOR)
                                .leftJoin(LOCKED_ACCOUNT).on(ADMINISTRATOR.ID_ACCOUNT.eq(LOCKED_ACCOUNT.ID_ACCOUNT))
                                .where(ADMINISTRATOR.ID_ACCOUNT.ne(account.getId())
                                                               .and(LOCKED_ACCOUNT.ID_ACCOUNT.isNull())));
  }

  /**
   * Queries the database to find out if the account is an active administrator, and is the last one.
   *
   * @param dslContext the {@link DSLContext}.
   * @param account the {@link Account} to check with.
   *
   * @return {@code true} the {@link Account} is the last active administrator, otherwise {@code false}.
   */
  public boolean isLastActiveAdministrator(final DSLContext dslContext, final Account account) {
    final int count = dslContext.selectCount()
                                    .from(ADMINISTRATOR)
                                    .leftJoin(LOCKED_ACCOUNT).on(ADMINISTRATOR.ID_ACCOUNT.eq(LOCKED_ACCOUNT.ID_ACCOUNT))
                                    .where(ADMINISTRATOR.ID_ACCOUNT.ne(account.getId())
                                                                   .and(LOCKED_ACCOUNT.ID_ACCOUNT.isNull()))
                                    .fetchSingle(0, int.class);
    return count == 0;
  }

  /** @return {@code true} if the database contains at least one active administrator, otherwise {@code false}. */
  public boolean hasActiveAdministrator() {
    return exists(dslContext ->
                      dslContext.select(ADMINISTRATOR.asterisk())
                                .from(ADMINISTRATOR)
                                .leftJoin(LOCKED_ACCOUNT).on(ADMINISTRATOR.ID_ACCOUNT.eq(LOCKED_ACCOUNT.ID_ACCOUNT))
                                .where(LOCKED_ACCOUNT.ID_ACCOUNT.isNull())
    );
  }

  // *******************************************************************************************************************
  // Data Retrieval
  // *******************************************************************************************************************

  /** @return all {@link Account}s in the database. */
  public List<Account> getAll() {
    return fetch(Account.ACCOUNT_MAPPER, dslContext -> dslContext.selectFrom(ACCOUNT));
  }

  /**
   * Retrieves the {@link Account} corresponding to the id provided.
   *
   * @param id the id of the {@link Account} to search for.
   *
   * @return an {@link Optional} containing the user.
   */
  public Optional<Account> findById(final long id) {
    return fetchOptional(Account.ACCOUNT_MAPPER,
                         dslContext -> dslContext.selectFrom(ACCOUNT)
                                                 .where(ACCOUNT.ID.eq(id)));
  }

  /**
   * Retrieves all {@link Account}s using the e-mail address given. Normally, e-mail addresses are unique, so a
   * singleton list or an empty one should be returned by this method.
   *
   * @param email the e-mail address.
   *
   * @return a list of {@link Account} instance.
   */
  public Optional<Account> findByEmail(final String email) {
    return fetchOptional(Account.ACCOUNT_MAPPER,
                         dslContext -> dslContext.selectFrom(ACCOUNT)
                                                 .where(ACCOUNT.EMAIL.eq(email)));
  }

  // *******************************************************************************************************************
  // Data Validation
  // *******************************************************************************************************************
  /**
   * Validates the provided {@link Account}, as it would be before its persistence.
   *
   * @param account the {@link Account} to validate.
   *
   * @return the {@link List} of {@link ValidationError} instances, empty if the account is valid.
   */
  public List<ValidationError> validate(final Account account) {
    return super.validate(account);
  }

  /**
   * Checks if the provided e-mail address is already used by another account than the one provided. The comparison
   * ignores the case and the surrounding blanks of {@code email}.
   *
   * @param account the {@link Account} to exclude from the search, typically the one being modified.
   * @param email the e-mail address to look for; it must not be {@code null}.
   *
   * @return {@code true} if another account uses the e-mail address, otherwise {@code false}.
   */
  public boolean emailAlreadyExists(final Account account, final String email) {
    return exists(dslContext -> dslContext.selectFrom(ACCOUNT)
                                          .where(ACCOUNT.EMAIL.equalIgnoreCase(email.trim()))
                                          .and(ACCOUNT.ID.ne(account.getId())));
  }

  /**
   * Checks if the provided e-mail address is already used by an account. The comparison ignores the case and the
   * surrounding blanks of {@code email}.
   *
   * @param email the e-mail address to look for; it must not be {@code null}.
   *
   * @return {@code true} if an account uses the e-mail address, otherwise {@code false}.
   */
  public boolean emailAlreadyExists(final String email) {
    return exists(dslContext -> dslContext.selectFrom(ACCOUNT)
                                          .where(ACCOUNT.EMAIL.equalIgnoreCase(email.trim())));
  }

}
