# Playwright Java BDD Framework

UI test framework built with Playwright, Java, Cucumber, JUnit 5 and Maven. It tests the login flow on the [practice site](https://hiraanachwani.com/practice/login).

- Scenarios in plain English (Gherkin), with step definitions and page objects kept separate
- Scenarios run in parallel, each with its own browser
- Dependency injection with PicoContainer, so there are no static or ThreadLocal browser objects
- Settings per environment, which you can override from the command line or environment variables
- Screenshot and Playwright trace saved when a scenario fails
- GitHub Actions workflow for Chromium and Firefox: `@smoke` on pull requests, `@regression` on pushes to `main` and nightly

## Requirements

Java 11 or newer. You don't need to install Maven: `./mvnw` downloads it (`mvnw.cmd` on Windows).

Playwright downloads its browsers on the first run. Chrome and Edge are not downloaded: install them yourself if you want to use them.

## Run the tests

| To run | Command |
|---|---|
| All scenarios | `./mvnw test` |
| One tag | `./mvnw test -Dcucumber.filter.tags="@smoke"` |
| A mix of tags | `./mvnw test -Dcucumber.filter.tags="@login and not @smoke"` |
| Another browser | `./mvnw test -Dbrowser=firefox` |
| A visible, slowed-down browser, one scenario at a time | `./mvnw test -Dthreads=1 -Dheadless=false -DslowMo=1000` |
| Only the scenarios that failed last time | `./mvnw test -Dcucumber.features="$(paste -sd, target/cucumber/rerun.txt)"` |

The rerun command is for macOS and Linux. Each run replaces `rerun.txt`, and `mvnw clean` deletes it.

Scenarios left out by a tag filter are reported as skipped. If no scenario matches, the build fails, so a misspelt tag can't look like a pass.

**Tags:** `@smoke`, `@regression`, `@login`, `@dashboard`, `@api`.

## Settings

The first place that has a value wins:

1. Command line: `-Dbrowser=firefox`
2. Environment variable: `TEST_` plus the name in capitals, with dots as underscores. `user.admin.password` becomes `TEST_USER_ADMIN_PASSWORD`
3. `src/main/resources/config/<env>.properties`
4. `src/main/resources/config/default.properties`

| Name | Default | Description |
|---|---|---|
| `env` | `practice` | Which environment file to load |
| `browser` | `chromium` | `chromium`, `chrome`, `edge`, `firefox` or `webkit` |
| `headless` | `true` | `false` shows the browser window |
| `slowMo` | `0` | Delay between actions, in milliseconds |
| `viewportWidth`, `viewportHeight` | `1920`, `1080` | Page size in pixels |
| `baseUrl` | set per environment | Site address |
| `user.<role>.username`, `user.<role>.password` | set per environment | Login for each role |

The number of parallel scenarios is set by `threads` in `pom.xml` (default `3`). Override it with `-Dthreads=N`.

**To add an environment**, create `config/<name>.properties` with its `baseUrl` and users, then run with `-Denv=<name>`.

The logins in `practice.properties` are public dummy users. Don't commit real passwords: use environment variables or your CI tool's secrets.

In GitHub Actions, add the repository secrets `TEST_USER_ADMIN_PASSWORD`, `TEST_USER_STUDENT_PASSWORD` and `TEST_USER_LOCKED_PASSWORD` (Settings > Secrets and variables > Actions). The workflow passes them to the tests as environment variables. A secret you don't define arrives empty, and the tests then use the value in the properties file, so the practice site works without any secrets.

## Project structure

```
├── .github/workflows/tests.yml                CI
├── docs/Playwright-Java-BDD-Interview-Questions.md
├── pom.xml
└── src/
    ├── main/
    │   ├── java/org/thementorleague/
    │   │   ├── api/                           ApiClient
    │   │   ├── auth/                          LoginStateCache
    │   │   ├── config/                        ConfigReader, User
    │   │   ├── driver/                        BrowserFactory, BrowserSession
    │   │   └── pages/                         BasePage, LoginPage, DashboardPage
    │   └── resources/config/                  default.properties, practice.properties
    └── test/
        ├── java/org/thementorleague/bdd/
        │   ├── RunCucumberTest.java           starts Cucumber from Maven
        │   ├── context/ScenarioContext.java   data shared between steps
        │   ├── hooks/Hooks.java               browser setup, cleanup and evidence
        │   └── steps/                         LoginSteps, DashboardSteps, ApiSteps, ParameterTypes
        └── resources/
            ├── features/                      login.feature, dashboard.feature, api.feature
            ├── junit-platform.properties      Cucumber settings
            └── logback-test.xml               log format
```

## Add a scenario

1. Write it in a `.feature` file under `src/test/resources/features`. Describe what the user does, not which buttons they click.
2. Reuse existing steps where you can. If a step is new, add it to a class in `steps`.
3. Put locators and page actions in a page object, not in the step.

A new step class asks for what it needs in its constructor, and PicoContainer supplies it:

```java
public class ProfileSteps {

    private final BrowserSession browser;

    public ProfileSteps(BrowserSession browser) {
        this.browser = browser;
    }

    @When("I open my profile")
    public void openProfile() {
        new ProfilePage(browser.page()).open();
    }
}
```

**Don't create page objects in the constructor, and don't use static fields.** The page exists only after the `@Before` hook has run, and static fields are shared by parallel scenarios.

To add a user role, add its `user.<role>.*` settings and add the role to the pattern in `ParameterTypes`.

### Start already logged in

`Given I am logged in as the admin user` skips the login form. The first scenario that asks for a user logs in through the UI with "Keep me logged in" ticked and saves the cookies and local storage to `target/auth/<user>.json`. Later scenarios open the browser with that file, already logged in. The files are made again on every run, so an expired login is never reused.

Use it in every scenario that isn't testing the login itself. It must be the scenario's first browser step. The practice site keeps its login in local storage only when "Keep me logged in" is ticked: Playwright can't save session storage.

### API requests

`ApiClient` sends HTTP requests through Playwright without opening a browser, with `get`, `post`, `put`, `patch`, `delete` and `postForm`. A scenario that uses only API steps never launches a browser. Use it to test an API, or to create test data faster than through the UI:

```java
APIResponse response = new ApiClient(browser.api()).withBearerToken(token).post("/api/users", Map.of("name", "Asha"));
assertThat(response).isOK();
```

Paths are relative to `baseUrl`. The practice site has no API, so `api.feature` checks only that its pages respond.

## When a scenario fails

- **Report:** open `target/cucumber/report.html`. It includes the screenshot and the trace file's name.
- **Trace:** saved to `target/traces/<scenario>-<id>.zip`. Open it at <https://trace.playwright.dev>, or with Node.js installed:

  ```bash
  npx playwright show-trace target/traces/<file>.zip
  ```

Traces and screenshots record what was on the screen and what was typed, including passwords. Treat them as sensitive when you test a real application, and open those traces locally.

## Learn more

- [Interview questions based on this framework](docs/Playwright-Java-BDD-Interview-Questions.md)
- [Every everyday Playwright operation, API testing and database verification explained, with interview questions](docs/Playwright-Java-Operations-Guide.md)
- [Cucumber documentation](https://cucumber.io/docs/)
- [Playwright for Java documentation](https://playwright.dev/java/docs/intro)
