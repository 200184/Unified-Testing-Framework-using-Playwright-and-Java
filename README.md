# Test Automation Framework

One Maven project for functional, API, database and performance testing, written in Java 21.

| Module | Tool | What it covers |
|---|---|---|
| `framework-core` | JUnit-free helpers | Config resolution, test data, JSON, retry, and the embedded demo app under test |
| `ui-tests` | Playwright for Java | Browser tests with page objects, failure screenshots and traces |
| `api-tests` | REST Assured + JSON schema | REST endpoints, status codes, payloads, schema validation |
| `db-tests` | JDBC (H2 default, PostgreSQL optional) | Constraints, transactions, queries against the database |
| `perf-tests` | Gatling (Java DSL) | Load simulations with response-time and success-rate assertions |

## Prerequisites

- JDK 21 and Maven 3.9+
- For UI tests: Playwright downloads its browser the first time it runs. If the machine cannot reach the download host, point `ui.browser.executablePath` at an installed Chrome or Chromium binary.

## Quick start

```bash
git clone https://github.com/200184/Unified-Testing-Framework-using-Playwright-and-Java.git
cd Unified-Testing-Framework-using-Playwright-and-Java
git checkout claude/bold-bohr-ezxnn1   # until merged into the default branch
```

Run everything. The embedded demo app starts automatically, so no servers are needed:

```bash
mvn test
```

Run only smoke-tagged tests across all modules:

```bash
mvn test -Dtest.groups=smoke
```

Run one module:

```bash
mvn -pl ui-tests test
mvn -pl api-tests test
mvn -pl db-tests test
```

Run the UI tests with a local Chrome/Chromium binary instead of Playwright's download:

```bash
mvn -pl ui-tests test -Dui.browser.executablePath=/path/to/chrome
```

Run the performance test (Gatling). It is not part of `mvn test`:

```bash
mvn -pl perf-tests gatling:test -Dgatling.simulationClass=com.framework.perf.UsersApiSimulation -Dperf.users=20
```

The embedded demo app is an in-process HTTP server with an HTML login flow and a JSON API. It starts automatically on a free port when `app.baseUrl` is not set.

## Pointing the suites at a real environment

Every setting can be overridden. Highest priority first: JVM property, environment variable, `-Denv=<name>` file, then `framework.properties`.

```bash
mvn test -Dapp.baseUrl=https://qa.example.com -Ddemo.username=qa_user -Ddemo.password=***
```

Environment variables use the upper-case key with `_` for `.`, for example `APP_BASEURL`.

To keep per-environment settings, add `framework-qa.properties` to `framework-core/src/main/resources/` and run `mvn test -Denv=qa`.

## Key settings

| Key | Default | Purpose |
|---|---|---|
| `app.baseUrl` | blank (embedded app) | System under test |
| `ui.browser` | `chromium` | `chromium`, `firefox` or `webkit` |
| `ui.headless` | `true` | Headless browser |
| `ui.browser.executablePath` | blank | Use a local browser binary |
| `api.token` | blank | Bearer token sent with every API request |
| `db.url` / `db.user` / `db.password` | in-memory H2 | JDBC connection |
| `perf.users` / `perf.durationSeconds` | `10` / `30` | Load shape |
| `perf.p95Ms` / `perf.minSuccessPercent` | `500` / `99` | Performance thresholds |

## Database tests against PostgreSQL

Start PostgreSQL, then:

```bash
mvn -pl db-tests test -Ddb.url=jdbc:postgresql://localhost:5432/qa -Ddb.user=qa -Ddb.password=qa
```

The schema in `db-tests/src/main/resources/db/schema.sql` uses standard SQL. `DbClient.isViolation()` maps constraint types to the SQLState codes each database uses, so the same assertions pass on H2 and PostgreSQL.

## Performance tests

```bash
# Embedded demo app, 20 users over 30 seconds
mvn -pl perf-tests gatling:test -Dgatling.simulationClass=com.framework.perf.UsersApiSimulation -Dperf.users=20

# Real environment
mvn -pl perf-tests gatling:test -Dgatling.simulationClass=com.framework.perf.UsersApiSimulation -Dapp.baseUrl=https://qa.example.com
```

The run fails when the p95 response time exceeds `perf.p95Ms` or the success rate drops below `perf.minSuccessPercent`. The HTML report is written to `perf-tests/target/gatling/`.

## Where artifacts go

- Surefire reports: `<module>/target/surefire-reports/`
- UI failure screenshots: `ui-tests/target/screenshots/`
- UI failure traces (open with `npx playwright show-trace <file>`): `ui-tests/target/traces/`
- Gatling reports: `perf-tests/target/gatling/`

## Adding tests

- **UI:** add a page object in `ui-tests/src/main/java/com/framework/ui/pages/` extending `BasePage`, then a class extending `BaseUiTest` under `ui-tests/src/test/java/`.
- **API:** use `ApiClient.create()` and REST Assured assertions. Put JSON schemas in `api-tests/src/test/resources/schemas/`.
- **DB:** extend `BaseDbTest`, which resets the schema before each test. Put SQL in `db-tests/src/main/resources/db/`.
- **Performance:** copy `UsersApiSimulation` and change the scenario. Thresholds come from config.

Tag tests with `@Tag("smoke")`, `@Tag("regression")` and so on, then select them with `-Dtest.groups=<tag expression>`.

## Roadmap (not built yet)

Accessibility (axe-core via Playwright), contract testing, mobile (Appium), security scanning, CI workflow, and Allure reporting.

## Jira configuration

Defaults: project key `test-project1`, and the stub Jira client (`InMemoryJiraClient`) because `jira.baseUrl` is blank. The stub seeds one story, `test-project1-1`, so the flow runs offline.

To use real Jira later, set these (the REST client is not implemented yet):

```bash
export JIRA_APITOKEN=<token from your Jira admin>
mvn test -Djira.projectKey=test-project1 -Djira.baseUrl=https://your-site.atlassian.net -Djira.user=you@example.com
```

Never commit a token. Use the environment variable or a CI secret.

## One orchestrator for local runs and Jenkins

`scripts/run-tests.sh` is the single entry point. It builds the framework once, runs the selected suites (each one runs even if another fails), writes `target/orchestrator/summary.txt`, and exits 1 if anything failed.

```bash
scripts/run-tests.sh                              # core, ui, api, db
scripts/run-tests.sh --suite api --tags smoke
scripts/run-tests.sh --suite all --base-url https://qa.example.com
RUN_PERF=true scripts/run-tests.sh --users 20 --duration 60
scripts/run-tests.sh --suite perf --users 5 --duration 10
```

Options can also be set as environment variables (`SUITE`, `TAGS`, `BASE_URL`, `ENV_NAME`, `RUN_PERF`, `PERF_USERS`, `PERF_DURATION`, `UI_BROWSER_PATH`).

### Jenkins

The `Jenkinsfile` at the repo root is a declarative pipeline. Its parameters (suite, tags, base URL, performance run) are passed to the orchestrator. It publishes JUnit results and archives screenshots, traces and the Gatling report.

Setup on the Jenkins side:
- Global Tool Configuration needs a JDK named `JDK21` and a Maven named `Maven3.9`. If your names differ, change them in the `tools` block.
- For UI tests, set `UI_BROWSER_PATH` on the agent, or let Playwright download its browser.
- Don't put secrets in parameters. Use Jenkins credentials and bind them as environment variables.

## Encrypted credentials

Login usernames and passwords live in properties files. Passwords are stored encrypted as `ENC(...)` and decrypted at runtime. The master key is never in the repo.

1. Set the master key on your machine or CI agent (keep it out of shell history):
   ```bash
   export FRAMEWORK_MASTER_KEY='<long random passphrase>'
   ```
2. Encrypt a password. It is read from stdin:
   ```bash
   printf '%s' 'the-real-password' | scripts/encrypt-secret.sh
   ```
   This prints `ENC(...)`. Put it in the properties file:
   ```properties
   app.username=qa_user
   app.password=ENC(...)
   ```
3. Run against that environment. Credentials are decrypted when the tests read them:
   ```bash
   scripts/run-tests.sh --base-url https://qa.example.com --env qa
   ```

With no `app.baseUrl`, the tests use the demo login (`demo.username` / `demo.password`) against the embedded app. Use `scripts/encrypt-secret.sh decrypt` to check a value. Passwords are never printed in test output.

## HTML test report

Each orchestrator run writes `target/report/index.html`. It is a self-contained page with:
- Totals: total, passed, failed, skipped, pass rate, and the overall verdict
- A per-module breakdown
- Failure details with messages
- A full test table with filter, timings, and the suite summary

Jenkins archives the report as a build artifact. Generate it alone with:
```bash
java -cp framework-core/target/classes com.framework.core.report.ReportGenerator . target/report
```

## Environments: dev, uat, prod

Each environment has one file in `framework-core/src/main/resources/environments/`:

| File | Environment | Writes allowed |
|---|---|---|
| `dev.properties` | DEV (non-production / NPE) | yes |
| `uat.properties` | UAT | yes |
| `prod.properties` | PROD | **no**: `env.readOnly=true` |

Each file holds that environment's:
- **URL** (`app.baseUrl`)
- **Login** (`app.username`, and `app.password` as `ENC(...)`)
- **API token** (`api.token`, optional, as `ENC(...)`)
- **Database** (`db.url`, `db.user`, `db.password` as `ENC(...)`)
- **SQL queries** (`query.*`) that override the defaults in `framework.properties`

The files ship with placeholders. Replace the URLs, users and database hosts with your real values before the first run.

### Storing the secrets

1. Create a master key for each environment and keep it in your CI secret store (Jenkins: `framework-master-key-dev`, `-uat`, `-prod`). Don't reuse one key across environments.
2. Encrypt each password and paste the output into the environment file:
   ```bash
   printf '%s' 'the-password' | FRAMEWORK_MASTER_KEY='<that environment's key>' scripts/encrypt-secret.sh
   ```
3. Commit only the `ENC(...)` values, never the plain passwords or the master key.

### Running against an environment

```bash
export FRAMEWORK_MASTER_KEY='<dev key>'
scripts/run-tests.sh --env dev
scripts/run-tests.sh --env uat --suite api
scripts/run-tests.sh --env prod            # read-only: only tests tagged "read" run
```

### Read-only protection (prod)

- Database writes, transactions and schema resets are blocked. The schema is never reset in a read-only environment.
- API `POST` and `DELETE` are blocked.
- The load test refuses to run, because it creates data.
- The orchestrator runs only `read`-tagged tests in a read-only environment, and skips performance tests.

These are checks in the framework, not database permissions. For production, also give the database user `SELECT`-only rights.

### Queries

Tests refer to queries by name with `DbQueries.sql("users.count")`. Defaults are in `framework.properties` under `query.*`. An environment overrides a query by setting the same key in its file, for example `query.users.count=SELECT COUNT(*) FROM app.users`.
