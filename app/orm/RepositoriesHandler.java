package orm;

import com.google.inject.Injector;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * {@code RepositoryHandler} acts as a dictionary of {@link Repository} instances, and of the repositories of vORM that
 * the models of the former ORM still load their relations from. {@code RepositoryHandler} is also the main entry point
 * to build any {@link Repository} instances.
 *
 * <pre><code>
 *   public final FoosRepository extends Repository<Foo> { ... }
 *
 *   PersistenceContext persistenceContext = ...
 *   FoosRepository foosRepository = RepositoryHandler.of(FoosRepository.class);
 * </code></pre>
 *
 * <p>{@link RepositoriesHandler#of(Class)} throws a {@link RepositoryException} if the repository does not provide a
 * constructor accepting a {@link PersistenceContext} argument.</p>
 */
@Singleton
public final class RepositoriesHandler {

  // *******************************************************************************************************************
  // Singleton
  // *******************************************************************************************************************
  /**
   * The unique instance of {@link RepositoriesHandler}. Even if set as {@link Singleton}, this will ensure that only
   * one instance exists.
   */
  private static RepositoriesHandler uniqueInstance = null;

  /**
   * Retrieves the {@link Repository} instance, of specific type {@link R}. If no repository corresponding to the type
   * given has been found in this handler, it will be injected into the dictionary and returned to the caller.
   *
   * @param repositoryType the specific type of {@link Repository} to retrieve.
   * @param <R> the specific type of {@link Repository}.
   *
   * @return a {@link Repository} instance, corresponding to {@link R}.
   *
   * @throws RepositoryException if {@link R} does not provide a constructor that take a {@link PersistenceContext}
   * argument.
   */
  public static <R> R of(final Class<R> repositoryType) {
    if (uniqueInstance == null) {
      uniqueInstance = new RepositoriesHandler();
    }
    return uniqueInstance.injectAndReturn(repositoryType);
  }

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The {@link Injector} to create instances of {@link Repository}, set by {@link #setInjector(Injector)}. */
  private static Injector injector;
  /** The dictionary of repositories, concurrent so that two requests can ask for a repository at the same time. */
  private final ConcurrentMap<Class<?>, Object> repositories;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Sets the {@link Injector} that creates the {@link Repository} instances. Guice calls this method once, at the
   * start of the application, through the static injection requested by {@link RepositoriesHandlerModule}: the models,
   * which are not built by Guice, reach their repositories through {@link #of(Class)}, a static entry point that
   * constructor injection cannot serve.
   *
   * @param applicationInjector the {@link Injector} of the application.
   */
  @Inject
  static void setInjector(final Injector applicationInjector) {
    injector = applicationInjector;
  }

  /**
   * Creates a new instance of {@link RepositoriesHandler}. This constructor is private, avoiding the instance creation
   * outside the single instance.
   */
  private RepositoriesHandler() {
    repositories = new ConcurrentHashMap<>();
  }

  // *******************************************************************************************************************
  // Repositories Dictionary Matters
  // *******************************************************************************************************************

  /** The error message, if an instantiation error occurs. */
  private static final String INSTANTIATION_ERROR =
      "The repository \"%s\" cannot be instanced. The implementation must have a constructor that takes a " +
      "PersistenceContext argument";

  /**
   * Retrieves the {@link Repository} instance, of specific type {@link R}, that is linked with the
   * {@link PersistenceContext} given.
   * <p>If the {@link PersistenceContext} is met for the first time, a new entry will be created in the dictionary.</p>
   * <p>If no {@link Repository} instance exists, a new instance will be created.</p>
   *
   * @param repositoryType the specific type of {@link Repository} to retrieve.
   * @param <R> the specific type of {@link Repository}.
   *
   * @return a {@link Repository} instance, corresponding to {@link R}.
   *
   * @throws RepositoryException if {@link R} does not provide a constructor that take a {@link PersistenceContext}
   * argument.
   */
  private <R> R injectAndReturn(final Class<R> repositoryType) {
    return inject(injector, repositories, repositoryType);
  }

  /**
   * Returns the {@link Repository} of type {@link R} held by the provided dictionary, creating it with the provided
   * {@link Injector} the first time it is requested. Package-private, so that the tests can give their own injector
   * and dictionary without touching the ones of the application.
   *
   * @param usedInjector the {@link Injector} creating the repositories, {@code null} while none has been injected.
   * @param dictionary the dictionary of the repositories already created; its {@link ConcurrentMap#computeIfAbsent}
   * creates each repository once, without any lock of this class.
   * @param repositoryType the specific type of {@link Repository} to retrieve.
   * @param <R> the specific type of {@link Repository}.
   *
   * @return the {@link Repository} instance, corresponding to {@link R}.
   *
   * @throws RepositoryException if no injector is available, or if the injector cannot create {@link R}.
   */
  @SuppressWarnings("unchecked")
  static <R> R inject(
      final Injector usedInjector,
      final ConcurrentMap<Class<?>, Object> dictionary,
      final Class<R> repositoryType) {
    if (usedInjector == null) {
      throw new RepositoryException(String.format(INSTANTIATION_ERROR, Injector.class.getName()));
    }
    try {
      return (R) dictionary.computeIfAbsent(repositoryType, usedInjector::getInstance);
    } catch (RuntimeException e) {
      throw new RepositoryException(String.format(INSTANTIATION_ERROR, repositoryType.getName()), e);
    }
  }

}
