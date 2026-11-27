package ch.varani.vorm.processor;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * {@code InMemoryCompiler} compiles sources held in strings with javac, on the class path of the tests and the
 * compiled jOOQ code of the test schema, with the {@link VormProcessor} given as the only processor: an instance of
 * the class under test, so that its coverage is measured.
 */
final class InMemoryCompiler {

  /** The compiled jOOQ code of the test schema. */
  private final Path jooqClasses;

  /**
   * Creates the compiler.
   *
   * @param jooqClasses the directory of the compiled jOOQ code.
   */
  InMemoryCompiler(final Path jooqClasses) {
    this.jooqClasses = jooqClasses;
  }

  /**
   * Compiles the sources of a directory, without processor (the generated jOOQ code).
   *
   * @param sources the directory of the sources.
   * @param classes the directory of the classes.
   * @return the diagnostics other than notes.
   * @throws IOException if the sources cannot be listed.
   */
  static List<Diagnostic<? extends JavaFileObject>> compileDirectory(final Path sources, final Path classes)
      throws IOException {
    final List<Path> files;
    try (Stream<Path> walk = Files.walk(sources)) {
      files = walk.filter(file -> file.toString().endsWith(".java")).toList();
    }
    final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, UTF_8)) {
      compiler.getTask(null, fileManager, diagnostics,
                       List.of("-proc:none", "-d", classes.toString(), "-classpath",
                               System.getProperty("java.class.path")),
                       null, fileManager.getJavaFileObjectsFromPaths(files)).call();
    }
    return diagnostics.getDiagnostics().stream().filter(diagnostic -> diagnostic.getKind() != Diagnostic.Kind.NOTE)
                      .toList();
  }

  /**
   * Compiles sources with the processor.
   *
   * @param output  the directory of the generated sources and of the classes.
   * @param sources the sources, by the qualified names of their top-level classes.
   * @return the result of the compilation.
   * @throws IOException if the directories cannot be created.
   */
  Compilation compile(final Path output, final Map<String, String> sources) throws IOException {
    final Path generated = Files.createDirectories(output.resolve("generated"));
    final Path classes = Files.createDirectories(output.resolve("classes"));
    final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    final List<JavaFileObject> files = new ArrayList<>();
    sources.forEach((name, source) -> files.add(new Source(name, source)));
    final boolean success;
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, UTF_8)) {
      final JavaCompiler.CompilationTask task = compiler.getTask(
          null, fileManager, diagnostics,
          List.of("-Xlint:all", "-Xlint:-processing", "-s", generated.toString(), "-d", classes.toString(),
                  "-classpath", System.getProperty("java.class.path") + java.io.File.pathSeparator + jooqClasses),
          null, files);
      task.setProcessors(List.of(new VormProcessor()));
      success = task.call();
    }
    return new Compilation(success, diagnostics.getDiagnostics(), generated, classes, jooqClasses);
  }

  /** {@code Source} is a source held in a string. */
  private static final class Source extends SimpleJavaFileObject {

    /** The content of the source. */
    private final String content;

    /**
     * Creates the source.
     *
     * @param name    the qualified name of its top-level class.
     * @param content its content.
     */
    Source(final String name, final String content) {
      super(URI.create("string:///" + name.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
      this.content = content;
    }

    /** {@inheritDoc} */
    @Override
    public CharSequence getCharContent(final boolean ignoreEncodingErrors) {
      return content;
    }

  }

  /**
   * {@code Compilation} is the result of a compilation.
   *
   * @param success     whether it succeeded.
   * @param diagnostics its diagnostics.
   * @param generated   the directory of the generated sources.
   * @param classes     the directory of the classes.
   * @param jooqClasses the directory of the compiled jOOQ code.
   */
  record Compilation(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics, Path generated,
                     Path classes, Path jooqClasses) {

    /**
     * Gives the errors, each written as its line followed by its message.
     *
     * @return the errors, in the order of javac.
     */
    List<String> errors() {
      return diagnostics.stream().filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                        .map(diagnostic -> diagnostic.getLineNumber() + ": " + diagnostic.getMessage(Locale.ROOT))
                        .toList();
    }

    /**
     * Gives the warnings.
     *
     * @return the messages of the warnings.
     */
    List<String> warnings() {
      return diagnostics.stream().filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.WARNING
                                                       || diagnostic.getKind() == Diagnostic.Kind.MANDATORY_WARNING)
                        .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
                        .toList();
    }

    /**
     * Reads a generated source.
     *
     * @param name the qualified name of its class.
     * @return its content.
     * @throws IOException if it was not generated.
     */
    String generatedSource(final String name) throws IOException {
      return Files.readString(generated.resolve(name.replace('.', '/') + ".java"));
    }

    /**
     * Opens a class loader on the compiled classes and the jOOQ code, child of the loader of the tests.
     *
     * @return the class loader, to close.
     * @throws IOException if a directory cannot be turned into a URL.
     */
    URLClassLoader classLoader() throws IOException {
      return new URLClassLoader(new URL[] {classes.toUri().toURL(), jooqClasses.toUri().toURL()},
                                InMemoryCompiler.class.getClassLoader());
    }

  }

}
