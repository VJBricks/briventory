// The Play plugin
addSbtPlugin("org.playframework" % "sbt-plugin" % "3.0.12")
addSbtPlugin("com.github.sbt" % "sbt-web" % "1.5.8")

// Retrieves sbt variables values
addSbtPlugin("com.eed3si9n" % "sbt-buildinfo" % "0.14.0")

// Test coverage. Its JaCoCo must read the class files of the JDK the project is built with (Java 25): no older
// JaCoCo may be forced here.
addSbtPlugin("com.github.sbt" % "sbt-jacoco" % "3.8.0")

// Tests using JUnit Jupiter
addSbtPlugin("com.github.sbt.junit" % "sbt-jupiter-interface" % "0.20.0")

// Dependencies check
addSbtPlugin("com.timushev.sbt" % "sbt-updates" % "0.7.1")

// Checkstyle Scanner
addSbtPlugin("software.purpledragon" % "sbt-checkstyle-plugin" % "4.0.1")
dependencyOverrides += "com.puppycrawl.tools" % "checkstyle" % "14.4.0"

// Automatic Digest and compression for Assets
addSbtPlugin("com.github.sbt" % "sbt-digest" % "2.1.0")
addSbtPlugin("com.github.sbt" % "sbt-gzip" % "2.0.0")

// Plugin version check (`sbt "reload plugins" dependencyUpdates`, job dependencies of the CI): an outdated plugin fails
// it, as an outdated library fails the build. The Scala library of the meta-build is the one of sbt 1 (2.12).
dependencyUpdatesFailBuild := true
dependencyUpdatesFilter -= moduleFilter(organization = "org.scala-lang")
