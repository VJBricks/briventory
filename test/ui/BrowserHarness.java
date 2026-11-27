package ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.Cookie;
import jupiter.ApplicationHandler;
import org.junit.jupiter.api.Assumptions;
import play.Application;
import play.api.mvc.SessionCookieBaker;
import play.test.TestServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Stream;

/**
 * The browser harness of the UI tests (AGENTS.md, section 8.7): it serves the shared Play application of the tests
 * (see {@link ApplicationHandler}) over real HTTP, and drives it with Playwright for Java in Chromium, Firefox and
 * WebKit.
 *
 * <h2>Usage</h2>
 * <p>A test class starts the harness once ({@link #start()} in a {@code @BeforeAll}, {@link #close()} in an
 * {@code @AfterAll}), runs each scenario once per browser of {@link #browsers()} (a {@code @MethodSource}), opens its
 * page with {@link #anonymous(String)} or {@link #signedInAs(String, long)}, navigates to {@link #url(String)}, and
 * closes the pages after each scenario ({@link #closePages()}). The HTTP server is started once for the whole test
 * JVM, and the test classes are {@code @Isolated}, so that their browsers never run beside the other tests.</p>
 *
 * <h2>Lenient for a developer, strict for the CI</h2>
 * <p>A developer may lack a browser: the harness runs the scenarios in the browsers that launched, and aborts (skips)
 * the class when none did. The CI may not: {@value #REQUIRED_BROWSERS_ENV} lists the browsers its image guarantees,
 * and the harness fails when one of them does not launch, so that a job that lost its browsers turns red instead of
 * exercising nothing. Locally, the browsers are installed with
 * {@code sbt "Test/runMain com.microsoft.playwright.CLI install chromium firefox webkit"}.</p>
 *
 * <h2>Signing in</h2>
 * <p>The session is the one the application writes after a sign-in (the identifier of the account under the key
 * {@code iduser}, see {@code controllers.auth.SessionHelper}), sealed by the {@link SessionCookieBaker} of the running
 * application: the cookie is signed with its key, as if it had issued it.</p>
 */
public final class BrowserHarness implements AutoCloseable {

  /** The port of the test server. */
  private static final int PORT = 19001;

  /** The environment variable listing, comma-separated, the browsers that must launch (set by the CI). */
  private static final String REQUIRED_BROWSERS_ENV = "BRIVENTORY_UI_BROWSERS";

  /** The browsers the harness tries to launch, in the order of the reports. */
  private static final List<String> ENGINES = List.of("chromium", "firefox", "webkit");

  /** The key of the session holding the identifier of the signed-in account. */
  private static final String SESSION_ACCOUNT_KEY = "iduser";

  /** How long the first load of a page may take, in milliseconds: a cold server and a cold browser. */
  private static final double WARM_UP_TIMEOUT = 60_000;

  /**
   * The HTTP server in front of the shared application, started by the first harness and never stopped by the tests:
   * stopping a {@link TestServer} stops its application, which the other test classes still use. The end of the
   * forked test JVM stops both (see {@code jupiter.J5Shutdown}).
   */
  private static TestServer server;

  /** The Playwright driver. */
  private final Playwright playwright;

  /** The browsers that launched, by name, in the order of {@link #ENGINES}. */
  private final Map<String, Browser> browsers;

  /**
   * The home folder Firefox runs with, created for this run and deleted with it: on macOS, Playwright's Firefox
   * otherwise reads the data folder of the installed Firefox, which the system does not let it read.
   */
  private final Path firefoxHome;

  /** The browser contexts opened by the current scenario, closed by {@link #closePages()}. */
  private final Queue<BrowserContext> openContexts = new ConcurrentLinkedQueue<>();

  /** Seals a session into the cookie the application accepts. */
  private final SessionCookieBaker cookieBaker;

  /**
   * Keeps the running parts of the harness.
   *
   * @param playwright the Playwright driver.
   * @param browsers the browsers that launched.
   * @param firefoxHome the home folder of Firefox, deleted on close.
   * @param cookieBaker the session cookie baker of the application.
   */
  private BrowserHarness(final Playwright playwright, final Map<String, Browser> browsers, final Path firefoxHome,
                         final SessionCookieBaker cookieBaker) {
    this.playwright = playwright;
    this.browsers = browsers;
    this.firefoxHome = firefoxHome;
    this.cookieBaker = cookieBaker;
  }

  /**
   * Serves the shared application and launches the browsers; aborts the calling test class when no browser launched
   * and none is required, fails when a required one did not launch.
   *
   * @return the running harness, which the caller closes.
   */
  public static BrowserHarness start() {
    final Application application = ApplicationHandler.sharedApplication();
    startServer(application);
    final Path home = temporaryHome();
    final Map<String, String> failures = new LinkedHashMap<>();
    Playwright playwright = null;
    Map<String, Browser> launched = Map.of();
    try {
      playwright = Playwright.create();
      launched = launchAll(playwright, home, failures);
    } catch (final RuntimeException driverUnavailable) {
      failures.put("driver", driverUnavailable.getMessage());
    }

    final List<String> required = requiredBrowsers();
    final Map<String, Browser> started = launched;
    final List<String> missing = required.stream().filter(name -> !started.containsKey(name)).toList();
    if (missing.isEmpty() && !launched.isEmpty()) {
      return new BrowserHarness(playwright, launched, home,
                                application.injector().instanceOf(SessionCookieBaker.class));
    }

    launched.values().forEach(Browser::close);
    if (playwright != null) {
      playwright.close();
    }
    deleteQuietly(home);
    if (!missing.isEmpty()) {
      throw new IllegalStateException(REQUIRED_BROWSERS_ENV + " requires " + required + ", but " + missing
                                      + " did not launch: " + failures);
    }
    Assumptions.abort("No Playwright browser launched (" + failures + "); install them with "
                      + "sbt \"Test/runMain com.microsoft.playwright.CLI install chromium firefox webkit\"");
    throw new IllegalStateException("unreachable: the test is aborted");
  }

  /**
   * Starts the HTTP server in front of the shared application, once for the whole test JVM.
   *
   * @param application the shared application.
   */
  private static synchronized void startServer(final Application application) {
    if (server == null) {
      server = new TestServer(PORT, application);
      server.start();
    }
  }

  /**
   * Reads the browsers the environment guarantees.
   *
   * @return the names of {@value #REQUIRED_BROWSERS_ENV}, or none when it is not set (a developer machine).
   */
  private static List<String> requiredBrowsers() {
    final String configured = System.getenv(REQUIRED_BROWSERS_ENV);
    if (configured == null || configured.isBlank()) {
      return List.of();
    }
    return Arrays.stream(configured.split(",")).map(String::strip).filter(name -> !name.isEmpty()).toList();
  }

  /**
   * Launches every engine that starts on this machine, headless.
   *
   * @param playwright the Playwright driver.
   * @param firefoxHome the home folder of Firefox.
   * @param failures filled with the reason of each engine that did not launch.
   *
   * @return the launched browsers, by name.
   */
  private static Map<String, Browser> launchAll(final Playwright playwright, final Path firefoxHome,
                                                final Map<String, String> failures) {
    final Map<String, Browser> launched = new LinkedHashMap<>();
    for (final String engine : ENGINES) {
      final BrowserType.LaunchOptions options = new BrowserType.LaunchOptions().setHeadless(true);
      final BrowserType type = switch (engine) {
        case "firefox" -> {
          final Map<String, String> environment = new HashMap<>(System.getenv());
          environment.put("HOME", firefoxHome.toString());
          environment.put("CFFIXED_USER_HOME", firefoxHome.toString());
          options.setEnv(environment);
          yield playwright.firefox();
        }
        case "webkit" -> playwright.webkit();
        default -> playwright.chromium();
      };
      try {
        launched.put(engine, type.launch(options));
      } catch (final RuntimeException unavailable) {
        final String message = String.valueOf(unavailable.getMessage()).strip();
        failures.put(engine, message.lines().findFirst().orElse(message));
      }
    }
    return launched;
  }

  /**
   * Creates the home folder of Firefox.
   *
   * @return a new, empty folder.
   */
  private static Path temporaryHome() {
    try {
      return Files.createTempDirectory("briventory-ui-firefox-home");
    } catch (final IOException e) {
      throw new UncheckedIOException("Cannot create a home folder for Firefox", e);
    }
  }

  /**
   * Deletes a folder and its content, ignoring what cannot be deleted.
   *
   * @param folder the folder.
   */
  private static void deleteQuietly(final Path folder) {
    try (Stream<Path> paths = Files.walk(folder)) {
      paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
    } catch (IOException | UncheckedIOException _) {
      // Left to the cleanup of the temporary files of the system.
    }
  }

  /** @return the names of the browsers that launched, in a stable order. */
  public List<String> browsers() {
    return List.copyOf(browsers.keySet());
  }

  /**
   * Absolutises a path of the application.
   *
   * @param path the path, as written in {@code conf/routes}.
   *
   * @return the URL of the path on the test server.
   */
  public String url(final String path) {
    return "http://localhost:" + PORT + path;
  }

  /**
   * Loads a page once in every browser, with a timeout sized for a cold server and cold browsers, so that the first
   * scenario does not pay for it.
   *
   * @param path the path of the page.
   */
  public void warmUp(final String path) {
    for (final String name : browsers()) {
      try (BrowserContext context = browserNamed(name).newContext()) {
        context.newPage().navigate(url(path), new Page.NavigateOptions().setTimeout(WARM_UP_TIMEOUT));
      }
    }
  }

  /**
   * Opens a page without session.
   *
   * @param browserName one of {@link #browsers()}.
   *
   * @return the page, closed by {@link #closePages()}.
   */
  public Page anonymous(final String browserName) {
    return openContext(browserName).newPage();
  }

  /**
   * Opens a page signed in as an account.
   *
   * @param browserName one of {@link #browsers()}.
   * @param accountId the identifier of the account.
   *
   * @return the page, closed by {@link #closePages()}.
   */
  public Page signedInAs(final String browserName, final long accountId) {
    final BrowserContext context = openContext(browserName);
    final play.api.mvc.Session session = new play.api.mvc.Session(
        scala.collection.immutable.Map.from(
            scala.jdk.javaapi.CollectionConverters.asScala(Map.of(SESSION_ACCOUNT_KEY, Long.toString(accountId)))));
    final play.api.mvc.Cookie baked = cookieBaker.encodeAsCookie(session);
    context.addCookies(List.of(new Cookie(baked.name(), baked.value()).setDomain("localhost").setPath("/")));
    return context.newPage();
  }

  /** Closes the pages opened by the current scenario, with their contexts. */
  public void closePages() {
    for (BrowserContext context = openContexts.poll(); context != null; context = openContexts.poll()) {
      context.close();
    }
  }

  /**
   * Opens a browser context and remembers it, for {@link #closePages()}.
   *
   * @param browserName one of {@link #browsers()}.
   *
   * @return the context.
   */
  private BrowserContext openContext(final String browserName) {
    final BrowserContext context = browserNamed(browserName).newContext();
    openContexts.add(context);
    return context;
  }

  /**
   * Resolves a launched browser by name.
   *
   * @param browserName the name.
   *
   * @return the browser.
   *
   * @throws IllegalArgumentException when it did not launch.
   */
  private Browser browserNamed(final String browserName) {
    final Browser browser = browsers.get(browserName);
    if (browser == null) {
      throw new IllegalArgumentException(browserName + " did not launch; launched: " + browsers.keySet());
    }
    return browser;
  }

  /**
   * Closes the pages, the browsers and the driver, and deletes the home folder of Firefox; the server keeps running.
   */
  @Override
  public void close() {
    closePages();
    browsers.values().forEach(Browser::close);
    playwright.close();
    deleteQuietly(firefoxHome);
  }

}
