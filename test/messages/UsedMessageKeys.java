package messages;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * {@code UsedMessageKeys} finds the message keys that the application uses, by reading its sources:
 * <ul>
 *   <li>the Twirl templates of {@code app/views}: {@code messages("…")}, {@code messages.at("…")},
 *   {@code Messages("…")};</li>
 *   <li>the Java code of {@code app} (the generated {@code app/jooq} excepted): the literal keys given to
 *   {@code ValidationError}, {@code withGlobalError}, {@code withError}, {@code messages.at}, to the
 *   {@code message()} of a constraint annotation, and the constants named {@code *ERROR*}, {@code *MESSAGE*} or
 *   {@code *KEY*} that hold a key.</li>
 * </ul>
 * A key built at run time (a variable given to {@code messages}) cannot be found this way: the code of Briventory has
 * none, and {@link #DYNAMIC_KEY} lets the test tell when one appears.
 */
final class UsedMessageKeys {

  /** A literal key given to {@code messages}, {@code messages.at} or {@code Messages} in a template. */
  private static final Pattern TEMPLATE_KEY = Pattern.compile("\\b[Mm]essages(?:\\.at)?\\(\\s*\"([^\"]+)\"");

  /** A call of {@code messages} or {@code messages.at} in a template whose first argument is not a literal. */
  static final Pattern DYNAMIC_KEY = Pattern.compile("\\b[Mm]essages(?:\\.at)?\\(\\s*[^\"\\s)]");

  /** A Java line that gives a message key: a validation error, a form error, a translation, a key constant. */
  private static final Pattern JAVA_KEY_LINE = Pattern.compile(
      "ValidationError|withGlobalError|withError|\\.at\\(|message\\(\\)"
      + "|static final String \\w*(ERROR|MESSAGE|KEY)\\w*");

  /** A string literal shaped as a message key: dotted segments, the first one starting with a lower-case letter. */
  private static final Pattern KEY_LITERAL = Pattern.compile("\"([a-z][A-Za-z0-9]*(?:\\.[A-Za-z0-9]+)+)\"");

  /** The generated jOOQ code, which uses no message. */
  private static final String JOOQ_SOURCES = "jooq";

  /** Not instantiable: a holder of static methods. */
  private UsedMessageKeys() {
  }

  /**
   * Finds the keys used by the application.
   *
   * @param root the root directory of the project.
   *
   * @return the keys used, each with the files (relative to {@code root}) using it, sorted.
   */
  static Map<String, Set<String>> find(final Path root) {
    final Map<String, Set<String>> keys = new TreeMap<>();
    for (final Path template : sources(root.resolve("app/views"), ".scala.html")) {
      collect(TEMPLATE_KEY.matcher(read(template)), root.relativize(template).toString(), keys);
    }
    for (final Path java : sources(root.resolve("app"), ".java")) {
      if (root.resolve("app").relativize(java).startsWith(JOOQ_SOURCES)) {
        continue;
      }
      for (final String line : read(java).lines().toList()) {
        if (JAVA_KEY_LINE.matcher(line).find()) {
          collect(KEY_LITERAL.matcher(line), root.relativize(java).toString(), keys);
        }
      }
    }
    return keys;
  }

  /**
   * Finds the templates calling {@code messages} with a key that is not a literal.
   *
   * @param root the root directory of the project.
   *
   * @return the templates (relative to {@code root}) with such a call, sorted.
   */
  static Set<String> templatesWithDynamicKeys(final Path root) {
    final Set<String> templates = new TreeSet<>();
    for (final Path template : sources(root.resolve("app/views"), ".scala.html")) {
      if (DYNAMIC_KEY.matcher(read(template)).find()) {
        templates.add(root.relativize(template).toString());
      }
    }
    return templates;
  }

  /**
   * Adds the keys of the first group of every match to the map.
   *
   * @param matcher the matcher over a source.
   * @param source  the source, relative to the root of the project.
   * @param keys    the map of the keys found, completed.
   */
  private static void collect(final Matcher matcher, final String source, final Map<String, Set<String>> keys) {
    while (matcher.find()) {
      keys.computeIfAbsent(matcher.group(1), key -> new TreeSet<>()).add(source);
    }
  }

  /**
   * Lists the files of a directory tree having an extension.
   *
   * @param directory the directory.
   * @param extension the extension (with its dot).
   *
   * @return the files, sorted.
   */
  private static List<Path> sources(final Path directory, final String extension) {
    try (Stream<Path> files = Files.walk(directory)) {
      return files.filter(file -> file.toString().endsWith(extension)).sorted().toList();
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Reads a source file.
   *
   * @param file the file.
   *
   * @return its text.
   */
  private static String read(final Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }

}
