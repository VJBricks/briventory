# Contributing

## Requirements

- **JDK 25** (Temurin), with `JAVA_HOME` pointing at it.
- **sbt** (the version of `project/build.properties` is downloaded by the launcher).
- **Docker**, for the development and test database.
- **Node.js** (26) and **Yarn** (4, through `corepack enable`), for the frontend assets of `assets/`.

## Database

The application and the tests use a PostgreSQL 19 database, `briventory-dev` on `localhost:5432` by default
(`conf/application.conf`; `BRIVENTORY_DB_*` override it). A disposable one, loaded with the schema and the test
fixtures:

```shell
docker run -d --name briventory-pg -p 5432:5432 \
  -e POSTGRES_USER=briventory -e POSTGRES_PASSWORD=briventory -e POSTGRES_DB=briventory-dev \
  -v "$PWD/conf/database:/briventory/database:ro" \
  -v "$PWD/docker/initdb/schema.sh:/docker-entrypoint-initdb.d/10-schema.sh:ro" \
  -v "$PWD/test/resources/database/fixtures.sql:/docker-entrypoint-initdb.d/20-fixtures.sql:ro" \
  postgres:19
```

`docker/initdb/schema.sh` loads the latest full schema of `conf/database`; the fixtures create an administrator, without
which the application stays in maintenance mode.

An existing database is upgraded by hand with the patch files, in order, e.g.
`psql -v ON_ERROR_STOP=1 -h localhost -U briventory -d briventory-dev -f conf/database/0.3.0-0.4.0.patch.sql`; the
application stays in maintenance mode while its major version differs from the `databaseVersion` of `build.sbt`.

## Commands

| Command | Purpose |
|---|---|
| `sbt run` | Run the application on http://localhost:9000 (builds the assets first if `assets/build` is missing) |
| `yarn --cwd assets watch` | Rebuild the TypeScript and Sass of `assets/` at each change, while `sbt run` runs |
| `yarn --cwd assets lint` | Check the TypeScript sources with ESLint |
| `sbt jacoco` | Run the tests with their coverage (`target/scala-*/jacoco/report/html/index.html`) |
| `sbt "testOnly models.AccountTest"` | Run one test suite |
| `sbt "testOnly ui.*"` | Run the browser tests (`test/ui`) |
| `sbt "Test/runMain com.microsoft.playwright.CLI install chromium firefox webkit"` | Install the browsers of the browser tests (once per Playwright version); without them, the browser tests are skipped |
| `sbt checkstyle Test/checkstyle` | Check the style of the main and test sources (zero violations) |
| `sbt dependencyUpdates` | Check the dependencies (`sbt "reload plugins" dependencyUpdates` for the plugins) |
| `sbt pipeline` | The whole quality gate: clean, dependencies, Checkstyle, compile, tests, coverage |
| `sbt dist` | Build the distribution (`target/universal/briventory-<version>.zip`) |

Warnings are compilation errors: a warning is fixed, not silenced.

## jOOQ sources

The code of `app/jooq/` is generated from the database by the sbt project `jooqGenerator` (configuration
`jooq-generator/briventory.xml`) and never edited by hand. Its generator is the one of vORM
(`vorm/codegen`, `ch.varani.vorm.codegen.VormGenerator`), which also writes on every table class the schema
annotations of vORM, the inheritance groups included: the database must be at the **current** schema (an older one
would lose its triggers in the generated code). With the development database loaded at the current schema:

```shell
sbt jooqGenerator/jooqGenerate
```

## vORM

vORM (`vorm/`, package `ch.varani.vorm`) is the ORM being built for Briventory (`doc/vorm-design.md`), in sbt projects
of their own (`vormCore`, `vormCodegen`, `vormProcessor`, `vormTestkit`) that the application aggregates: `sbt jacoco`,
`checkstyle` or `dependencyUpdates` run on them too, and `sbt vormCodegen/test` runs the tests of one of them. The tests
of `vormCodegen`, `vormProcessor` and `vormTestkit` create, and drop, schemas of their own in the database of the tests
(`BRIVENTORY_DB_*`, same defaults).

## Docker image

```shell
sbt dist
docker build -f docker/Dockerfile -t briventory:local .
```

## Commits

The rules of the project — for humans and coding agents — are those of `AGENTS.md`. In short: no commit on the
default branch (merge requests only), every modified file comes with its tests, zero Checkstyle violation, documentation
in English for the code.

## IntelliJ IDEA

Import the code style `varani_idea_style.xml` (Settings > Editor > Code Style > Import Scheme) and the Checkstyle
configuration `checkstyle.xml` (CheckStyle-IDEA plugin).
