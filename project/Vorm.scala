import sbt._
import sbt.Keys.TaskStreams

import java.io.{PrintWriter, StringWriter}
import javax.tools.{Diagnostic, DiagnosticCollector, JavaFileObject, ToolProvider}
import scala.jdk.CollectionConverters._

/**
 * <code>Vorm</code> runs the generation pass of vORM: javac, in annotation processing only (<code>-proc:only</code>),
 * with the processor of vORM, on the sources of the persistence layer of the application. The processor rejects the
 * entities that do not match the schema (the diagnostics are those of javac, the task fails) and generates the
 * metamodels and the bases of the repositories into a directory of managed sources, which the compilation of the
 * application then compiles with the other sources.
 *
 * The pass is a source generator rather than a processor of the compilation itself: in the mixed compilation of Play,
 * the Scala compiler reads the Java sources first, and cannot resolve a class that javac would only generate during
 * the same compilation.
 */
object Vorm {

  /** The annotation processor of vORM. */
  private val processor = "ch.varani.vorm.processor.VormProcessor"

  /**
   * Generates the code of vORM, again only when a source or the processor changed since the last run.
   *
   * @param sources       the Java sources read by the processor: the entities, their repositories, the jOOQ code.
   * @param classpath     the class path of the sources (the libraries of the application, vorm-core).
   * @param processorpath the class path of the processor.
   * @param output        the directory of the generated sources, emptied at each run.
   * @param streams       the streams of the task: its cache directory and its log.
   * @return the generated sources.
   */
  def generate(sources: Seq[File], classpath: Seq[File], processorpath: Seq[File], output: File,
               streams: TaskStreams): Seq[File] = {
    val processorFiles = processorpath.flatMap(entry => if (entry.isDirectory) (entry ** "*").get() else Seq(entry))
    val cached = FileFunction.cached(streams.cacheDirectory / "vorm", FilesInfo.lastModified, FilesInfo.exists) {
      _ => run(sources, classpath, processorpath, output, streams.log)
    }
    cached((sources ++ processorFiles).toSet).toSeq.sorted
  }

  /**
   * Runs javac in annotation processing only.
   *
   * @param sources       the Java sources read by the processor.
   * @param classpath     the class path of the sources.
   * @param processorpath the class path of the processor.
   * @param output        the directory of the generated sources.
   * @param log           the log of the task, which receives the diagnostics of javac.
   * @return the generated sources.
   */
  private def run(sources: Seq[File], classpath: Seq[File], processorpath: Seq[File], output: File,
                  log: Logger): Set[File] = {
    IO.delete(output)
    IO.createDirectory(output)
    val compiler = ToolProvider.getSystemJavaCompiler
    val diagnostics = new DiagnosticCollector[JavaFileObject]
    val fileManager = compiler.getStandardFileManager(diagnostics, null, null)
    val options = Seq("-proc:only", "-implicit:none", "-Xlint:all", "-Xlint:-processing", "-Werror",
                      "-processor", processor,
                      "-processorpath", processorpath.mkString(java.io.File.pathSeparator),
                      "-classpath", classpath.mkString(java.io.File.pathSeparator),
                      "-s", output.getAbsolutePath)
    val messages = new StringWriter
    val succeeded = try {
      compiler.getTask(new PrintWriter(messages), fileManager, diagnostics, options.asJava, null,
                       fileManager.getJavaFileObjectsFromFiles(sources.asJava)).call().booleanValue()
    } finally fileManager.close()
    diagnostics.getDiagnostics.asScala.foreach { diagnostic =>
      if (diagnostic.getKind == Diagnostic.Kind.ERROR) log.error(diagnostic.toString) else log.warn(diagnostic.toString)
    }
    if (messages.toString.nonEmpty) log.info(messages.toString)
    if (!succeeded) sys.error("vORM: the annotation processor rejected the persistence layer (see the errors above)")
    (output ** "*.java").get().toSet
  }

}
