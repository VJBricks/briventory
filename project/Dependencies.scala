/** <code>Dependencies</code> holds the versions shared by several dependencies of the build. */
object Dependencies {
  lazy val scalaVersion = "3.8.4"

  lazy val jacksonVersion = "2.23.0"
  lazy val jacksonAnnotationsVersion = "2.23"

  lazy val assertjVersion = "3.27.7"

  lazy val junitInterfaceVersion = "0.20.0"
  lazy val junitVersion = "6.1.3"

  lazy val postgresqlVersion = "42.7.15"

  lazy val jjwtVersion = "0.13.0"

  lazy val jooqVersion = "3.21.10"

  lazy val mockitoVersion = "5.25.0"

  /* The browsers of a Playwright client are those of its own version: it equals the Playwright version of the CI image
     (SBT_DOCKER_IMAGE of .gitlab-ci.yml), which the job test checks. */
  lazy val playwrightVersion = "1.65.1"
}
