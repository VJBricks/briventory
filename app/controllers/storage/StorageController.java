package controllers.storage;

import controllers.ErrorsController;
import controllers.auth.SessionHelper;
import controllers.auth.SignedInAuthenticator;
import models.Account;
import models.Container;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.MessagesApi;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Security;
import repositories.ContainerTypesRepository;
import repositories.ContainersRepository;
import repositories.LockerSizesRepository;

import javax.inject.Inject;
import java.util.List;
import java.util.Optional;


/**
 * The {@code StorageController} serves the storage pages of a signed-in account: its containers (private and shared),
 * their lockers, and the container types and locker sizes they are built from.
 */
@Security.Authenticated(SignedInAuthenticator.class)
public final class StorageController extends Controller {

  // *******************************************************************************************************************
  // Injected Attributes
  // *******************************************************************************************************************
  /** The injected instance of {@link MessagesApi}. */
  private final MessagesApi messagesApi;
  /** The injected instance of {@link FormFactory}. */
  private final FormFactory formFactory;
  /** The injected instance of {@link SessionHelper}. */
  private final SessionHelper sessionHelper;
  /** The injected instance of {@link ErrorsController}. */
  private final ErrorsController errorsController;
  /** The injected instance of {@link ContainerTypesRepository}. */
  private final ContainerTypesRepository containerTypesRepository;
  /** The injected instance of {@link LockerSizesRepository}. */
  private final LockerSizesRepository lockerSizesRepository;
  /** The injected instance of {@link ContainersRepository}. */
  private final ContainersRepository containersRepository;
  /** The injected instance of {@link views.html.storage.storage}. */
  private final views.html.storage.storage storage;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a new instance of {@link StorageController}, by using dependency injection.
   *
   * @param messagesApi the {@link MessagesApi}.
   * @param formFactory the {@link FormFactory}.
   * @param sessionHelper the {@link SessionHelper}.
   * @param errorsController the {@link ErrorsController}.
   * @param containerTypesRepository the {@link ContainersRepository}.
   * @param lockerSizesRepository the {@link LockerSizesRepository}.
   * @param containersRepository the {@link ContainersRepository}.
   * @param storage the {@link views.html.storage.storage}.
   */
  @Inject
  public StorageController(final MessagesApi messagesApi,
                           final FormFactory formFactory,
                           final SessionHelper sessionHelper,
                           final ErrorsController errorsController,
                           final ContainerTypesRepository containerTypesRepository,
                           final LockerSizesRepository lockerSizesRepository,
                           final ContainersRepository containersRepository,
                           final views.html.storage.storage storage) {
    this.messagesApi = messagesApi;
    this.formFactory = formFactory;
    this.sessionHelper = sessionHelper;
    this.errorsController = errorsController;
    this.containerTypesRepository = containerTypesRepository;
    this.lockerSizesRepository = lockerSizesRepository;
    this.containersRepository = containersRepository;
    this.storage = storage;
  }

  // *******************************************************************************************************************
  // Entry Points
  // *******************************************************************************************************************

  /**
   * Display the <em>storage</em> page, with the filter form and the container types and locker sizes (all of them,
   * and the unused ones).
   *
   * @param request the {@link Http.Request}.
   *
   * @return the {@link views.html.storage.storage} page, or the <em>forbidden</em> page if the account of the session
   * cannot be found.
   */
  public Result storage(final Http.Request request) {
    final Optional<Account> accountOptional = sessionHelper.retrieveAccount(request);
    if (accountOptional.isPresent()) {
      final var preferred = messagesApi.preferred(request);
      return ok(storage.render(accountOptional.get(),
                               formFactory.form(FilterForm.class),
                               containerTypesRepository.findAll(),
                               containerTypesRepository.getUnused(),
                               lockerSizesRepository.findAll(),
                               lockerSizesRepository.getUnused(),
                               request,
                               preferred));
    }
    return errorsController.forbidden(request);
  }

  /**
   * Returns the HTML fragment listing the containers matching the {@link FilterForm} submitted (called in AJAX by the
   * storage page).
   *
   * @param request the {@link Http.Request}, holding the {@link FilterForm} data.
   *
   * @return the {@link views.html.storage.containers} fragment, a {@code 400 Bad Request} if the filters cannot be
   * bound, or the <em>forbidden</em> page if the account of the session cannot be found.
   */
  public Result containers(final Http.Request request) {
    final Optional<Account> accountOptional = sessionHelper.retrieveAccount(request);
    if (accountOptional.isPresent()) {
      final var preferred = messagesApi.preferred(request);
      final Form<FilterForm> boundForm = formFactory.form(FilterForm.class).bindFromRequest(request);
      // Filters that cannot be bound (e.g. an identifier that is not a number) are the client's error, not ours.
      if (boundForm.hasErrors()) {
        return badRequest();
      }
      final FilterForm filterForm = boundForm.get();

      final Account account = accountOptional.get();
      final List<Container> containers = containersRepository.findAll(account,
                                                                      filterForm.getSharedContainers(),
                                                                      filterForm.getPrivateContainers(),
                                                                      filterForm.getIdContainerType(),
                                                                      filterForm.getIdLockerSize());

      return ok(views.html.storage.containers.render(containers, preferred));
    }
    return errorsController.forbidden(request);
  }

  /**
   * Will display the locker sizes. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result lockerSizes() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

  /**
   * Will display the lockers. Not implemented yet.
   *
   * @return a {@code 501 Not Implemented} result.
   */
  public Result lockers() {
    return status(Http.Status.NOT_IMPLEMENTED);
  }

}
