package messages;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * {@code MessagesIntegrityTest} enforces the integrity of the message files {@code conf/messages.*} (AGENTS.md, §1.6
 * and §13): Briventory's own replacement of the private {@code play-messages-analyser}. It reads the files and the
 * sources from the disk, the forked test JVM running in the root directory of the project; it needs neither the
 * application nor the database.
 * <ul>
 *   <li>{@link Syntax}: every file is valid UTF-8, has no homoglyph, no literal escape, no lone apostrophe, well-formed
 *   continuation lines, no duplicate key, and is divided into sections;</li>
 *   <li>{@link Keys}: every key used by the templates and the Java code exists in every file (or in the
 *   {@code messages.default} of Play), every key of a file is used (or overrides one of Play), and every file has the
 *   same keys.</li>
 * </ul>
 */
@DisplayName("Message files")
final class MessagesIntegrityTest {

  /** The directory of the message files. */
  private static final Path CONF = Path.of("conf");

  /** The name of the message files: {@code messages.<language>}. */
  private static final Pattern MESSAGE_FILE = Pattern.compile("messages\\.[a-z]{2}(-[A-Z]{2})?");

  /** The message file of Play, on the classpath, holding the keys Play itself provides (e.g. {@code error.*}). */
  private static final String PLAY_DEFAULT_MESSAGES = "messages.default";

  /**
   * The templates allowed to call {@code messages} with a key that is not a literal, with the reason: their keys come
   * from their callers, where this test finds them (e.g. a field constructor translating the label given by its form).
   * None today.
   */
  private static final Map<String, String> DYNAMIC_KEY_TEMPLATES = Map.of();

  /** The first code point of the Cyrillic blocks (Cyrillic and Cyrillic Supplement). */
  private static final int CYRILLIC_FIRST = 0x0400;

  /** The last code point of the Cyrillic blocks (Cyrillic and Cyrillic Supplement). */
  private static final int CYRILLIC_LAST = 0x052F;

  /** The first code point of the CJK blocks (from the CJK Radicals Supplement to the CJK Unified Ideographs). */
  private static final int CJK_FIRST = 0x2E80;

  /** The last code point of the CJK blocks (from the CJK Radicals Supplement to the CJK Unified Ideographs). */
  private static final int CJK_LAST = 0x9FFF;

  /** The first code point of the Halfwidth and Fullwidth Forms (fullwidth Latin letters look like Latin ones). */
  private static final int FULLWIDTH_FIRST = 0xFF00;

  /** The last code point of the Halfwidth and Fullwidth Forms. */
  private static final int FULLWIDTH_LAST = 0xFFEF;

  /** A Unicode escape written literally (e.g. {@code u2013} or {@code –}) instead of the character itself. */
  private static final Pattern LITERAL_ESCAPE = Pattern.compile("(?<![\\p{L}\\d])\\\\?u[0-9A-Fa-f]{4}(?![\\p{L}\\d])");

  /** A run of apostrophes: in a MessageFormat value, every run must be doubled (even length). */
  private static final Pattern APOSTROPHES = Pattern.compile("'+");

  /** A line ending with more than one backslash, where §13.3 requires exactly one for a continuation. */
  private static final Pattern MULTIPLE_CONTINUATION = Pattern.compile("\\\\\\\\$");

  /** The rule line of a section header: {@code # ---…}. */
  private static final Pattern SECTION_RULE = Pattern.compile("^# -{3,}$");

  /** The title line of a section header: {@code # [Category Name]}. */
  private static final Pattern SECTION_TITLE = Pattern.compile("^# \\[[^\\]]+\\]$");

  /** Instantiated by JUnit (which reaches private constructors), for its nested groups of tests. */
  private MessagesIntegrityTest() {
    // Nothing to initialise: the groups read the files themselves.
  }

  /**
   * Lists the message files of the application.
   *
   * @return the paths of {@code conf/messages.*}, sorted.
   *
   * @throws IOException if {@code conf} cannot be listed.
   */
  static Stream<Path> messageFiles() throws IOException {
    try (Stream<Path> files = Files.list(CONF)) {
      return files.filter(file -> MESSAGE_FILE.matcher(file.getFileName().toString()).matches())
          .sorted()
          .toList()
          .stream();
    }
  }

  /**
   * Reads every message file.
   *
   * @return the message files, by name.
   */
  private static Map<String, MessagesFile> readAll() {
    try (Stream<Path> files = messageFiles()) {
      return files.map(MessagesIntegrityTest::read)
          .collect(Collectors.toMap(MessagesFile::name, Function.identity(), (a, b) -> a, TreeMap::new));
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Reads a message file, failing with its name when it is not valid UTF-8.
   *
   * @param path the path of the file.
   *
   * @return the {@link MessagesFile}.
   */
  private static MessagesFile read(final Path path) {
    try {
      return MessagesFile.read(path);
    } catch (final IOException e) {
      throw new UncheckedIOException(path + " cannot be read as UTF-8", e);
    }
  }

  /**
   * There is at least one message file, and it is {@code messages.en}, the language of the application today.
   *
   * @throws IOException if {@code conf} cannot be listed.
   */
  @Test
  @DisplayName("conf/messages.en exists")
  void testEnglishExists() throws IOException {
    try (Stream<Path> files = messageFiles()) {
      Assertions.assertTrue(files.anyMatch(file -> file.endsWith("messages.en")), "conf/messages.en is missing");
    }
  }

  /** The checks of the syntax of each file (§1.6, §13.2, §13.3). */
  @Nested
  @DisplayName("syntax")
  class Syntax {

    /**
     * Every file decodes as strict UTF-8: a malformed byte sequence fails the reading.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("is valid UTF-8")
    void testUtf8(final Path path) {
      Assertions.assertDoesNotThrow(() -> MessagesFile.read(path));
    }

    /**
     * No file contains a Cyrillic, CJK or fullwidth character, which looks like a Latin one or does not belong to a
     * language of the application.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("has no homoglyph")
    void testNoHomoglyph(final Path path) {
      final MessagesFile file = read(path);
      final List<String> findings = new ArrayList<>();
      for (int index = 0; index < file.lines().size(); index++) {
        final String line = file.lines().get(index);
        final int lineNumber = index + 1;
        line.codePoints().filter(MessagesIntegrityTest::isForeignScript).forEach(codePoint -> findings.add(
            "line " + lineNumber + ": U+" + Integer.toHexString(codePoint).toUpperCase()));
      }
      Assertions.assertEquals(List.of(), findings, file.name() + " contains foreign characters");
    }

    /**
     * No value holds a Unicode escape written literally ({@code u2013}): the character itself is written.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("has no literal escape")
    void testNoLiteralEscape(final Path path) {
      final MessagesFile file = read(path);
      final List<String> findings = file.entries().stream()
          .filter(entry -> LITERAL_ESCAPE.matcher(entry.value()).find())
          .map(entry -> entry.key() + " (line " + entry.line() + ")")
          .toList();
      Assertions.assertEquals(List.of(), findings, file.name() + " has literal escapes");
    }

    /**
     * Every apostrophe of a value is doubled ({@code ''}): MessageFormat swallows a lone one, and the text after it.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("doubles every apostrophe")
    void testApostrophes(final Path path) {
      final MessagesFile file = read(path);
      final List<String> findings = new ArrayList<>();
      for (final MessagesFile.Entry entry : file.entries()) {
        final Matcher matcher = APOSTROPHES.matcher(entry.value());
        while (matcher.find()) {
          if (matcher.group().length() % 2 != 0) {
            findings.add(entry.key() + " (line " + entry.line() + ")");
          }
        }
      }
      Assertions.assertEquals(List.of(), findings, file.name() + " has lone apostrophes");
    }

    /**
     * A continued value ends each of its lines but the last with exactly one backslash, and its last line is a value
     * line, neither blank nor a comment nor the end of the file.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("continues values with exactly one backslash")
    void testContinuations(final Path path) {
      final MessagesFile file = read(path);
      final List<String> lines = file.lines();
      final List<String> findings = new ArrayList<>();
      for (int index = 0; index < lines.size(); index++) {
        final String line = lines.get(index).stripTrailing();
        if (line.startsWith("#") || !line.endsWith("\\")) {
          continue;
        }
        if (MULTIPLE_CONTINUATION.matcher(line).find()) {
          findings.add("line " + (index + 1) + ": more than one backslash");
        } else if (index + 1 == lines.size() || lines.get(index + 1).isBlank()
            || lines.get(index + 1).strip().startsWith("#")) {
          findings.add("line " + (index + 1) + ": continued by nothing");
        }
      }
      Assertions.assertEquals(List.of(), findings, file.name() + " has malformed continuations");
    }

    /**
     * No key is defined twice: Play would keep one of the values silently.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("defines each key once")
    void testNoDuplicate(final Path path) {
      final MessagesFile file = read(path);
      final Set<String> seen = new TreeSet<>();
      final Set<String> duplicates = new TreeSet<>();
      file.entries().forEach(entry -> {
        if (!seen.add(entry.key())) {
          duplicates.add(entry.key());
        }
      });
      Assertions.assertEquals(Set.of(), duplicates, file.name() + " defines keys twice");
    }

    /**
     * The keys are grouped by category under section headers (§13.2): every title {@code # [Name]} sits between two
     * rules {@code # ---}, and the first key comes after a header.
     *
     * @param path the message file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("messages.MessagesIntegrityTest#messageFiles")
    @DisplayName("is divided into sections")
    void testSections(final Path path) {
      final MessagesFile file = read(path);
      final List<String> lines = file.lines();
      final List<String> findings = new ArrayList<>();
      int titles = 0;
      for (int index = 0; index < lines.size(); index++) {
        if (!SECTION_TITLE.matcher(lines.get(index)).matches()) {
          continue;
        }
        titles++;
        final boolean ruledAbove = index > 0 && SECTION_RULE.matcher(lines.get(index - 1)).matches();
        final boolean ruledBelow = index + 1 < lines.size() && SECTION_RULE.matcher(lines.get(index + 1)).matches();
        if (!ruledAbove || !ruledBelow) {
          findings.add("line " + (index + 1) + ": header without its two rules");
        }
      }
      Assertions.assertTrue(titles > 0, file.name() + " has no section header");
      final int firstTitle = indexOfFirst(lines, SECTION_TITLE);
      file.entries().stream()
          .filter(entry -> entry.line() - 1 < firstTitle)
          .forEach(entry -> findings.add(entry.key() + " (line " + entry.line() + ") comes before any section"));
      Assertions.assertEquals(List.of(), findings, file.name() + " is not divided into sections");
    }

  }

  /** The checks of the keys against the sources and between the files (§1.6). */
  @Nested
  @TestInstance(TestInstance.Lifecycle.PER_CLASS)
  @DisplayName("keys")
  class Keys {

    /** The message files, by name. */
    private Map<String, MessagesFile> files;

    /** The keys used by the sources, with the files using them. */
    private Map<String, Set<String>> used;

    /** The keys provided by Play itself ({@code messages.default}). */
    private Set<String> playKeys;

    /**
     * Reads the message files, the sources and the {@code messages.default} of Play once for the checks of this group.
     *
     * @throws IOException if {@code messages.default} cannot be read.
     */
    @BeforeAll
    void readSources() throws IOException {
      files = readAll();
      used = UsedMessageKeys.find(Path.of(""));
      try (InputStream input = MessagesIntegrityTest.class.getClassLoader()
          .getResourceAsStream(PLAY_DEFAULT_MESSAGES)) {
        Assertions.assertNotNull(input, PLAY_DEFAULT_MESSAGES + " of Play is not on the classpath");
        playKeys = Set.copyOf(MessagesFile.parse(PLAY_DEFAULT_MESSAGES,
                                                 new String(input.readAllBytes(), StandardCharsets.UTF_8)).keys());
      }
    }

    /** The sources use message keys: the scan of {@link UsedMessageKeys} finds them. */
    @Test
    @DisplayName("are found in the sources")
    void testKeysFound() {
      Assertions.assertTrue(used.containsKey("credits.title"), "credits.title of credits.scala.html is not found");
      Assertions.assertTrue(used.containsKey("auth.signup.error.email.exist"),
                            "auth.signup.error.email.exist of the Java forms is not found");
    }

    /** No template builds a key at run time, except the field constructors listed with their reason. */
    @Test
    @DisplayName("are literals in the templates")
    void testNoDynamicKey() {
      final Set<String> dynamic = new TreeSet<>(UsedMessageKeys.templatesWithDynamicKeys(Path.of("")));
      dynamic.removeAll(DYNAMIC_KEY_TEMPLATES.keySet());
      Assertions.assertEquals(Set.of(), dynamic, "templates translate keys this test cannot check");
    }

    /** Every key used by the sources exists in every message file, or is provided by Play. */
    @Test
    @DisplayName("used by the sources exist in every file")
    void testUsedKeysExist() {
      final Map<String, Set<String>> missing = new TreeMap<>();
      files.values().forEach(file -> used.forEach((key, sources) -> {
        if (!file.keys().contains(key) && !playKeys.contains(key)) {
          missing.computeIfAbsent(file.name() + ": " + key, k -> new TreeSet<>()).addAll(sources);
        }
      }));
      Assertions.assertEquals(Map.of(), missing, "keys used by the sources are missing");
    }

    /** Every key of a file is used by the sources, or overrides a message of Play. */
    @Test
    @DisplayName("of the files are used")
    void testNoUnusedKey() {
      final Set<String> unused = new TreeSet<>();
      files.values().forEach(file -> file.keys().stream()
          .filter(key -> !used.containsKey(key) && !playKeys.contains(key))
          .forEach(key -> unused.add(file.name() + ": " + key)));
      Assertions.assertEquals(Set.of(), unused, "keys are defined but never used");
    }

    /** Every file defines the same keys as {@code messages.en}, the reference of today. */
    @Test
    @DisplayName("are the same in every file")
    void testSameKeys() {
      final Set<String> reference = new TreeSet<>(files.get("messages.en").keys());
      files.values().forEach(file -> Assertions.assertEquals(reference, new TreeSet<>(file.keys()),
                                                             file.name() + " differs from messages.en"));
    }

  }

  /**
   * Tells whether a character belongs to a script that has no place in the message files of the application.
   *
   * @param codePoint the code point.
   *
   * @return {@code true} for a Cyrillic, CJK or fullwidth character.
   */
  private static boolean isForeignScript(final int codePoint) {
    return codePoint >= CYRILLIC_FIRST && codePoint <= CYRILLIC_LAST
        || codePoint >= CJK_FIRST && codePoint <= CJK_LAST
        || codePoint >= FULLWIDTH_FIRST && codePoint <= FULLWIDTH_LAST;
  }

  /**
   * Finds the first line matching a pattern.
   *
   * @param lines   the lines.
   * @param pattern the pattern.
   *
   * @return the index of the first matching line, or the number of lines if none matches.
   */
  private static int indexOfFirst(final List<String> lines, final Pattern pattern) {
    for (int index = 0; index < lines.size(); index++) {
      if (pattern.matcher(lines.get(index)).matches()) {
        return index;
      }
    }
    return lines.size();
  }

}
