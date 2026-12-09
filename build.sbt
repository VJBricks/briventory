import com.github.sbt.jacoco.report.JacocoThresholds

import scala.collection.Seq
import com.typesafe.sbt.web.pipeline.Pipeline
import scala.sys.process.Process

name := """Briventory"""
description := "Inventory and orders of LEGO® and compatible parts, based on the BrickLink catalog."
maintainer := "briventory@varani.ch"
organization := "ch.varani"
version := "0.1.0-SNAPSHOT"

/* The job token of a GitLab CI job, for the dependency proxy of the GitLab instance (ci/coursier-mirror.properties):
   the dependencies of every project of the build (ThisBuild: vORM and the jOOQ generator included) are resolved through
   it. The realm is the one of the 401 challenge of the proxy; the host is the one of the GitLab server running the
   job, so that no host name is written in this public file. Outside the CI, nothing is added (project/credentials.sbt
   does the same for the plugins). */
ThisBuild / credentials ++= (for (token <- sys.env.get("CI_JOB_TOKEN"); host <- sys.env.get("CI_SERVER_HOST"))
  yield Credentials("GitLab dependencies", host, "gitlab-ci-token", token)).toSeq

/* The database schema version this application works with (the database_revision of the configuration table). */
lazy val databaseVersion = SettingKey[String]("databaseVersion", "The compatible database version.")
  .withRank(KeyRanks.Invisible)
databaseVersion := "0.4.0"

/* Every measured line, instruction, branch, method and class is covered (AGENTS.md, section 8.1): the thresholds of
   the application and of vORM are at 100 %, and a change that leaves code uncovered fails the build. */
lazy val fullCoverage = JacocoReportSettings().withFormats(JacocoReportFormats.XML, JacocoReportFormats.HTML)
  .withThresholds(JacocoThresholds(
    instruction = 100.0,
    method = 100.0,
    branch = 100.0,
    complexity = 100.0,
    line = 100.0,
    clazz = 100.0))

val scala3Version = Dependencies.scalaVersion
val targetPath = "./target/scala-" + scala3Version
scalaVersion := scala3Version

/* The application aggregates the projects of vORM, so that the tasks of the quality gate (dependencyUpdates,
   checkstyle, compile, test, jacoco) run on them too; it depends on vorm-core only, and runs vorm-processor before
   its compilation (generation pass of vORM, below); its tests depend on vorm-testkit. */
lazy val root = project.in(file(".")).enablePlugins(PlayJava, SbtWeb, BuildInfoPlugin)
  .dependsOn(vormCore, vormTestkit % Test)
  .aggregate(vormCore, vormCodegen, vormProcessor, vormTestkit)
  .settings(
    buildInfoKeys := Seq[BuildInfoKey](name, version, maintainer, databaseVersion),
    buildInfoObject := "BriventoryBuildInfo",
    buildInfoPackage := "utils"
  )

// #####################################################################################################################
// vORM
// #####################################################################################################################
/* vORM (doc/vorm-design.md, package ch.varani.vorm) is the declarative ORM of Briventory, written to be used by other
   applications: its projects know nothing of Briventory nor of Play, their only dependency is jOOQ (JUnit too, for the
   test kit). They are pure Java projects, held to the rules of the application: Javadoc and Checkstyle, warnings as
   errors, JUnit 6 tests and 100 % coverage, dependencies up to date. As long as vORM lives in this repository, it
   shares the version of Briventory. */
lazy val vormSettings = Seq(
  organization := "ch.varani",
  version := (LocalRootProject / version).value,
  scalaVersion := scala3Version,
  crossPaths := false,
  autoScalaLibrary := false,
  publish / skip := true,
  // No annotation processor runs on vORM itself.
  javacOptions ++= Seq("-Xlint:all", "-proc:none", "-Werror"),
  // javadoc rejects the options of javac (-Xlint): the Javadoc of vORM, packaged by stage, has its own checks.
  Compile / doc / javacOptions := Seq("-quiet", "-Xdoclint:all", "-Werror"),
  libraryDependencies ++= Seq(
    "org.assertj" % "assertj-core" % Dependencies.assertjVersion % Test,
    "com.github.sbt.junit" % "jupiter-interface" % Dependencies.junitInterfaceVersion % Test,
    "org.junit.jupiter" % "junit-jupiter-api" % Dependencies.junitVersion % Test,
    "org.junit.jupiter" % "junit-jupiter-engine" % Dependencies.junitVersion % Test,
    "org.junit.jupiter" % "junit-jupiter-params" % Dependencies.junitVersion % Test
  ),
  Test / fork := true,
  testOptions += Tests.Argument(jupiterTestFramework, "-q", "-v"),
  dependencyUpdatesFailBuild := true,
  dependencyUpdatesFilter -= moduleFilter(organization = "org.jacoco", name = "org.jacoco.agent"),
  checkstyleConfigLocation :=
    CheckstyleConfigLocation.File(((ThisBuild / baseDirectory).value / "checkstyle.xml").toString),
  checkstyleSeverityLevel := CheckstyleSeverityLevel.Error,
  jacocoReportSettings := fullCoverage
)

/* The tests of vORM that need a PostgreSQL create their own schemas in the database given by VORM_TEST_DB_*: the
   database of the tests of the application (BRIVENTORY_DB_*, conf/application.conf, and the same defaults). */
lazy val vormDatabaseTests = Seq(
  libraryDependencies += "org.postgresql" % "postgresql" % Dependencies.postgresqlVersion % Test,
  Test / javaOptions ++= Seq("-Dorg.jooq.no-logo=true", "-Dorg.jooq.no-tips=true"),
  Test / envVars := {
    def env(name: String, default: String) = sys.env.getOrElse(s"BRIVENTORY_DB_$name", default)
    val database = s"${env("HOST", "localhost")}:${env("PORT", "5432")}/${env("NAME", "briventory-dev")}"
    Map(
      "VORM_TEST_DB_URL" -> s"jdbc:postgresql://$database",
      "VORM_TEST_DB_USER" -> env("USER", "briventory"),
      "VORM_TEST_DB_PASSWORD" -> env("PASSWORD", "briventory")
    )
  }
)

/* The annotations, types and runtime of vORM, used by the application. Its tests of the repositories run against
   PostgreSQL. */
lazy val vormCore = project.in(file("vorm/core")).settings(vormSettings, vormDatabaseTests).settings(
  name := "vorm-core",
  libraryDependencies += "org.jooq" % "jooq" % Dependencies.jooqVersion
)

/* The extended jOOQ generator (ch.varani.vorm.codegen.VormGenerator), used by the project jooqGenerator only: the
   application never depends on it, so that jooq-codegen and jooq-meta never reach it. Its tests generate the code of
   schemas they create in PostgreSQL. */
lazy val vormCodegen = project.in(file("vorm/codegen")).dependsOn(vormCore).settings(vormSettings, vormDatabaseTests)
  .settings(
    name := "vorm-codegen",
    libraryDependencies ++= Seq(
      "org.jooq" % "jooq-codegen" % Dependencies.jooqVersion,
      "org.jooq" % "jooq-meta" % Dependencies.jooqVersion
    )
  )

/* The annotation processor of vORM (ch.varani.vorm.processor.VormProcessor), run by the generation pass of the
   application (project/Vorm.scala): the application never depends on it. Its tests generate the jOOQ code of schemas
   they create in PostgreSQL with vorm-codegen, compile models against it in memory, and run the generated code. */
lazy val vormProcessor = project.in(file("vorm/processor")).dependsOn(vormCore, vormCodegen % Test)
  .settings(vormSettings, vormDatabaseTests)
  .settings(name := "vorm-processor")

/* The test kit of vORM (ch.varani.vorm.testkit): the generic contracts that the tests of an application extend, as
   the inheritance test contract, which reads the schema annotations generated by vorm-codegen at run time. A
   dependency of the tests of the application only, built on JUnit (compile scope here). Its tests generate the jOOQ
   code of a schema they create in PostgreSQL, as those of the processor, and run the contracts against it. */
lazy val vormTestkit = project.in(file("vorm/testkit")).dependsOn(vormCore, vormCodegen % Test)
  .settings(vormSettings, vormDatabaseTests)
  .settings(
    name := "vorm-testkit",
    libraryDependencies += "org.junit.jupiter" % "junit-jupiter-api" % Dependencies.junitVersion
  )

/* The generator of the jOOQ code of app/jooq/, from the schema of a database loaded with conf/database
   (jooq-generator/briventory.xml): `sbt jooqGenerator/jooqGenerate`. A project of its own, which the application
   neither aggregates nor depends on, so that jooq-codegen and jooq-meta (brought by vorm-codegen, whose generator it
   runs) are never dependencies of the application. It runs in the root directory, where its configuration finds
   app/. */
lazy val jooqGenerate = taskKey[Unit]("Generates the jOOQ code of app/jooq/ from the database")
lazy val jooqGenerator = project.in(file("jooq-generator")).dependsOn(vormCodegen).settings(
  name := "briventory-jooq-generator",
  scalaVersion := scala3Version,
  crossPaths := false,
  autoScalaLibrary := false,
  publish / skip := true,
  libraryDependencies ++= Seq(
    "org.postgresql" % "postgresql" % Dependencies.postgresqlVersion
  ),
  dependencyUpdatesFailBuild := true,
  Compile / run / fork := true,
  Compile / run / baseDirectory := (root / baseDirectory).value,
  // The log of jOOQ goes to stderr: printed as is, not as errors of sbt.
  Compile / run / outputStrategy := Some(StdoutOutput),
  jooqGenerate := (Compile / runMain)
    .toTask(" org.jooq.codegen.GenerationTool jooq-generator/briventory.xml").value
)

/* The generation pass of vORM (project/Vorm.scala): the annotation processor checks the entities and generates their
   metamodels and the bases of their repositories into the managed sources, compiled with the application. It runs
   before the compilation, on the sources of the persistence layer only (they never reference the code that Twirl and
   the routes generate in Scala): the Scala compiler of a mixed compilation reads the Java sources, and cannot read a
   class that javac would generate in the same compilation. */
lazy val vormSources = settingKey[Seq[File]]("The source directories read by the annotation processor of vORM")
vormSources := Seq("models", "repositories", "orm", "database", "jooq").map(baseDirectory.value / "app" / _)
Compile / sourceGenerators += Def.task {
  Vorm.generate(vormSources.value.flatMap(directory => (directory ** "*.java").get()),
                (Compile / dependencyClasspath).value.files,
                (vormProcessor / Compile / fullClasspath).value.files,
                (Compile / sourceManaged).value / "vorm",
                streams.value)
}.taskValue

// To check the updatable plugin versions: `sbt reload plugins dependencyUpdates`.

/* True when the build runs in the GitLab CI/CD pipeline. */
val underPipeline = System.getenv("CI") != null

// Disable the ScalaDoc generation
Compile / doc / sources := Seq.empty
Compile / packageDoc / publishArtifact := false

// #####################################################################################################################
// Dependencies
// #####################################################################################################################

libraryDependencies ++= Seq(
  javaJdbc,
  guice,

  "jakarta.persistence" % "jakarta.persistence-api" % "3.2.0",
  "jakarta.validation" % "jakarta.validation-api" % "3.1.1",
  "javax.validation" % "validation-api" % "2.0.1.Final",
  "org.jooq" % "jooq" % Dependencies.jooqVersion,
  "org.jooq" % "jool" % "0.9.16",

  "org.ehcache" % "ehcache" % "3.12.0",
  "io.dropwizard.metrics" % "metrics-core" % "4.2.40"
)

// Override Jackson version over the entire Play project
libraryDependencies ++= Seq(
  "com.fasterxml.jackson.core" % "jackson-core" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.core" % "jackson-annotations" % Dependencies.jacksonAnnotationsVersion,
  "com.fasterxml.jackson.datatype" % "jackson-datatype-jdk8" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.datatype" % "jackson-datatype-jsr310" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.dataformat" % "jackson-dataformat-cbor" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.module" % "jackson-module-parameter-names" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.module" %% "jackson-module-scala" % Dependencies.jacksonVersion,
  "com.fasterxml.jackson.core" % "jackson-databind" % Dependencies.jacksonVersion
)

// Libraries
libraryDependencies ++= Seq(
  "org.apache.commons" % "commons-text" % "1.15.0",
  "commons-validator" % "commons-validator" % "1.11.0",
  "org.postgresql" % "postgresql" % Dependencies.postgresqlVersion,
  "org.semver" % "api" % "0.9.33",
  "me.gosimple" % "nbvcxz" % "1.5.1",
  "at.favre.lib" % "bcrypt" % "0.10.2",
  "io.jsonwebtoken" % "jjwt-api" % Dependencies.jjwtVersion,
  "io.jsonwebtoken" % "jjwt-impl" % Dependencies.jjwtVersion,
  "io.jsonwebtoken" % "jjwt-jackson" % Dependencies.jjwtVersion
)

// Testing libraries
libraryDependencies ++= Seq(
  "org.assertj" % "assertj-core" % Dependencies.assertjVersion % Test,
  "org.awaitility" % "awaitility" % "4.4.0" % Test,
  "com.github.sbt.junit" % "jupiter-interface" % Dependencies.junitInterfaceVersion % Test,
  "org.junit.jupiter" % "junit-jupiter-api" % Dependencies.junitVersion % Test,
  "org.junit.jupiter" % "junit-jupiter-engine" % Dependencies.junitVersion % Test,
  "org.junit.jupiter" % "junit-jupiter-params" % Dependencies.junitVersion % Test,
  "org.mockito" % "mockito-core" % Dependencies.mockitoVersion % Test,
  "org.mockito" % "mockito-junit-jupiter" % Dependencies.mockitoVersion % Test,
  // Browser automation of the UI tests (test/ui): the Java binding drives its own browsers, no Node.js toolchain.
  "com.microsoft.playwright" % "playwright" % Dependencies.playwrightVersion % Test
)

// Dependencies Check Directives
dependencyUpdatesFailBuild := true
/* The JaCoCo agent is brought by sbt-jacoco, and must match the JaCoCo that instruments the classes: it follows the
   plugin, never a version of its own. */
dependencyUpdatesFilter -= moduleFilter(organization = "org.jacoco", name = "org.jacoco.agent")

addCommandAlias("pipeline",
                ";clean;dependencyUpdates;jooqGenerator/dependencyUpdates;checkstyle;Test/checkstyle;compile;test;jacoco")

// #####################################################################################################################
// Compilation & Execution directives
// #####################################################################################################################
// Treat warning as error
scalacOptions ++= Seq("-feature", "-Werror")
javacOptions ++= Seq("-Xlint:all", "-Xlint:-processing", "-proc:full", "-Werror")
javaOptions ++= Seq("-XX:+EnableDynamicAgentLoading", "--enable-native-access=ALL-UNNAMED")

pipelineStages := Seq(digest, gzip)

// #####################################################################################################################
// Frontend assets (Yarn)
// #####################################################################################################################
/* The frontend assets are built by Yarn under assets/ (TypeScript, Sass and the files of the libraries, see
   assets/rollup.config.mjs) into assets/build, served as assets at the root of /assets. In the CI/CD pipeline, the job
   assets builds them and hands assets/build to the sbt jobs: sbt never runs Yarn there (its image has no Node.js).
   Elsewhere, sbt builds them when assets/build is missing, and rebuilds them for production when it packages the
   application; during development, `yarn --cwd assets watch` rebuilds them at each change. */
lazy val assetsDir = settingKey[File]("The Yarn project of the frontend assets")
assetsDir := baseDirectory.value / "assets"
lazy val assetsBuildDir = settingKey[File]("The directory of the built frontend assets")
assetsBuildDir := assetsDir.value / "build"
Assets / unmanagedResourceDirectories += assetsBuildDir.value

/**
 * Runs Yarn in the directory of the frontend assets, installing its packages first when they are missing.
 *
 * @param directory the directory of the Yarn project.
 * @param arguments the arguments of Yarn.
 */
def yarn(directory: File, arguments: String*): Unit = {
  def run(args: Seq[String]): Unit = {
    val exitCode = Process("yarn" +: args, directory).!
    if (exitCode != 0) sys.error(s"yarn ${args.mkString(" ")} failed with the exit code $exitCode")
  }
  if (!(directory / "node_modules").exists()) run(Seq("install", "--immutable"))
  run(arguments)
}

lazy val cleanAssets = taskKey[Unit]("Removes the built frontend assets")
lazy val buildAssets = taskKey[Unit]("Builds the frontend assets (TypeScript, Sass, libraries)")
lazy val buildAssetsIfMissing = taskKey[Unit]("Builds the frontend assets when they have never been built")
lazy val lintAssets = taskKey[Unit]("Checks the TypeScript sources with ESLint")
lazy val buildAssetsProduction = taskKey[Pipeline.Stage]("Rebuilds the frontend assets, minified, for production")

cleanAssets := yarn(assetsDir.value, "run", "clean")
buildAssets := yarn(assetsDir.value, "run", "build")
buildAssetsIfMissing := { if (!assetsBuildDir.value.exists()) yarn(assetsDir.value, "run", "build") }
lintAssets := yarn(assetsDir.value, "run", "lint")
buildAssetsProduction := {
  val directory = assetsDir.value
  val buildDirectory = assetsBuildDir.value
  mappings => {
    yarn(directory, "run", "build:production")
    // The names of the shared chunks change from a build to the next: the mappings of the previous build are dropped.
    mappings.filterNot { case (file, _) => file.toPath.startsWith(buildDirectory.toPath) } ++
      Path.allSubpaths(buildDirectory)
  }
}

if (underPipeline) {
  pipelineStages := Seq(digest, gzip)
} else {
  clean := (clean dependsOn cleanAssets).value
  Assets / unmanagedResources := (Assets / unmanagedResources).dependsOn(buildAssetsIfMissing).value
  pipelineStages := Seq(buildAssetsProduction, digest, gzip)
}

// #####################################################################################################################
// Tests
// #####################################################################################################################
Test / fork := true
/* The test classes run concurrently in the forked JVM, as their methods do (test/resources/junit-platform.properties);
   the tests sharing a resource of the database declare it with @ResourceLock (jupiter.TestResources). */
Test / testForkedParallel := true
/* Mockito mocks final classes (the repositories) with its inline mock maker, an agent that Java 25 no longer lets it
   attach to itself: it is given to the forked test JVM. */
Test / javaOptions ++= (Test / dependencyClasspath).value.files
  .find(_.getName.startsWith("mockito-core-"))
  .map(agent => s"-javaagent:${agent.getAbsolutePath}")
  .toSeq

/* The script-src of the Content Security Policy (conf/application.conf) gains `http:` in development and tests only
   (AGENTS.md, section 12.3); %CSP_NONCE_PATTERN% is the nonce pattern of Play, replaced by the nonce of each response. */
val devScriptSrc = "%CSP_NONCE_PATTERN% 'strict-dynamic' https: http:"
PlayKeys.devSettings += "play.filters.csp.directives.script-src" -> devScriptSrc
Test / javaOptions += s"-Dplay.filters.csp.directives.script-src=$devScriptSrc"

// Make verbose tests
testOptions += Tests.Argument(jupiterTestFramework, "-q", "-v")

/* Generated code is not measured: the jOOQ classes (app/jooq), the classes Play generates from conf/routes (the
   router, the reverse routes and their JavaScript variants), which SonarQube does not analyse either, and the build
   information generated by sbt-buildinfo. */
jacocoExcludes := Seq("jooq.*",
                      "utils.BriventoryBuildInfo*",
                      "router.*",
                      "controllers.routes*",
                      "controllers.Reverse*",
                      "controllers.*.routes*",
                      "controllers.*.Reverse*",
                      "controllers.javascript.*",
                      "controllers.*.javascript.*")
jacocoReportSettings := fullCoverage

// #####################################################################################################################
// Checkstyle
// #####################################################################################################################

checkstyleConfigLocation := CheckstyleConfigLocation.File(baseDirectory(_ / "checkstyle.xml").value.toString)
checkstyleSeverityLevel := CheckstyleSeverityLevel.Error

// #####################################################################################################################
// SonarQube
// #####################################################################################################################
/* The properties read by sonar-scanner (job code_analysis). The server and its token are CI/CD variables
   (SONAR_HOST_URL, SONAR_TOKEN), read by sonar-scanner itself: they are never written in this file.
   The projects of vORM are analysed with the application: their sources, classes, test reports and coverage are added
   to those of the application. */
lazy val sonarProperties = settingKey[Map[String, String]]("The properties of sonar-project.properties")
lazy val vormDirectories = Seq("vorm/core", "vorm/codegen", "vorm/processor")
/**
 * Lists a path of the application followed by the same path in each project of vORM, as Sonar reads a list.
 *
 * @param application the path of the application.
 * @param vorm        the path, relative to a project of vORM.
 */
def withVorm(application: String, vorm: String): String = (application +: vormDirectories.map(_ + "/" + vorm))
  .mkString(",")
sonarProperties := Map(
  "sonar.projectKey" -> Option(System.getenv("SONAR_PROJECT_KEY")).getOrElse("briventory"),
  "sonar.projectName" -> "Briventory",
  "sonar.projectVersion" -> version.value,
  "sonar.sources" -> withVorm("app", "src/main"),
  "sonar.tests" -> withVorm("test", "src/test"),
  "sonar.java.source" -> "25",
  "sonar.java.binaries" -> withVorm(targetPath + "/classes", "target/classes"),
  "sonar.java.test.binaries" -> withVorm(targetPath + "/test-classes", "target/test-classes"),
  "sonar.java.libraries" -> "./target/universal/stage/lib",
  "sonar.java.test.libraries" -> "./target/universal/stage/lib",
  "sonar.exclusions" -> "**/app/jooq/**",
  "sonar.junit.reportPaths" -> withVorm("./target/test-reports", "target/test-reports"),
  "sonar.coverage.jacoco.xmlReportPaths" -> withVorm(targetPath + "/jacoco/report/jacoco.xml",
                                                     "target/jacoco/report/jacoco.xml"),
  "sonar.qualitygate.wait" -> "true"
)

lazy val writeSonarProperties = taskKey[Unit]("Write the sonar-project.properties file")
writeSonarProperties := {
  val content = sonarProperties.value.map { case (k, v) => s"$k=$v" }.mkString("", "\n", "\n")
  sbt.IO.write(baseDirectory.value / "sonar-project.properties", content)
}

compile := ((Compile / compile) dependsOn writeSonarProperties).value

