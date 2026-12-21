# Playwright with Java and Cucumber BDD: Interview Questions

Every question here is based on something built in this repo, so you can open the file named under "In this repo" and show the answer in real code.

For Playwright itself (locators, auto-waiting, every everyday operation and assertion), see [Playwright-Java-Operations-Guide.md](Playwright-Java-Operations-Guide.md). This document covers what BDD adds.

**Topics**

1. [BDD basics](#1-bdd-basics)
2. [Gherkin](#2-gherkin)
3. [Step definitions](#3-step-definitions)
4. [Hooks](#4-hooks)
5. [Sharing state and dependency injection](#5-sharing-state-and-dependency-injection)
6. [Runner, JUnit and tags](#6-runner-junit-and-tags)
7. [Framework design and configuration](#7-framework-design-and-configuration)
8. [Parallel execution](#8-parallel-execution)
9. [CI and the JUnit Platform](#9-ci-and-the-junit-platform)
10. [Reports and debugging](#10-reports-and-debugging)
11. [Scenario questions](#11-scenario-questions)
12. [Practice tasks](#12-practice-tasks)

---

## 1. BDD basics

### Q1. What is BDD?

Behaviour-Driven Development is a way of working in which business people, developers and testers agree on examples of how the software should behave, before it is built. Those examples can then be automated.

The conversation is the main point. Cucumber is only the tool that runs the examples.

### Q2. How is BDD different from TDD?

| | TDD | BDD |
|---|---|---|
| Focus | How a unit of code works | How the system behaves for a user |
| Written in | Code | Plain language, such as Gherkin |
| Read by | Developers | The whole team |

### Q3. What are the main parts of a Cucumber framework?

| Part | Job | In this repo |
|---|---|---|
| Feature file | Scenarios in plain English | `login.feature` |
| Step definition | Connects a step to Java code | `LoginSteps` |
| Page object | Locators and page actions | `LoginPage` |
| Hooks | Setup and cleanup | `Hooks` |
| Runner | Starts Cucumber | `RunCucumberTest` |

### Q4. When would you not use Cucumber?

When nobody outside the test team reads the scenarios. The feature files then become an extra layer to maintain, and plain JUnit or TestNG tests are simpler. Saying this in an interview shows you understand the cost as well as the benefit.

### Q5. How does this project differ from the TestNG version?

| TestNG project | This project |
|---|---|
| `LoginTest` methods | Scenarios in `login.feature` |
| `BaseTest` with `@BeforeMethod` / `@AfterMethod` | `Hooks` with `@Before` / `@After` |
| `@DataProvider` | `Scenario Outline` and data tables |
| `ThreadLocal` page | `BrowserSession` injected by PicoContainer |
| TestNG groups (not used there) | Tags |

The login and dashboard page objects carried over almost unchanged, because they never depended on the test runner.

---

## 2. Gherkin

### Q6. What do Given, When and Then mean?

- `Given`: the starting state
- `When`: the action
- `Then`: the expected result

`And` and `But` continue the previous keyword. Cucumber ignores the keyword when it matches a step, so `Given I log out` and `When I log out` run the same method.

### Q7. What is a Background?

Steps that run before every scenario in the file. Keep it short, and use it only for steps that every scenario needs.

**In this repo:** `login.feature` uses one. `dashboard.feature` doesn't, because one scenario must not open the login page first.

### Q8. What is the difference between Background and a `@Before` hook?

| Background | `@Before` hook |
|---|---|
| Visible in the feature file | Hidden in the code |
| For steps that matter to the reader | For technical setup, such as opening a browser |
| Applies to one file | Applies to all scenarios, or to those with a tag |

Hooks run before the Background.

### Q9. What is the difference between Scenario and Scenario Outline?

A `Scenario` runs once. A `Scenario Outline` runs once for each row in its `Examples` table.

```gherkin
Scenario Outline: Login is refused for <reason>
  When I log in with username "<username>" and password "<password>"
  Then I see the login error "Incorrect username or password."

  Examples:
    | reason           | username | password       |
    | a wrong password | admin    | wrong-password |
    | an unknown user  | nobody   | any-password   |
```

Using `<reason>` in the title gives each row a readable name in the report.

### Q10. What is the difference between Examples and a data table?

`Examples` runs the whole scenario again for each row. A data table passes a list or table to one step, and the scenario runs once.

```gherkin
Then I see the login errors:
  | Username is required. |
  | Password is required. |
```

### Q11. What is the difference between declarative and imperative steps?

```gherkin
# Imperative: describes the screen
When I type "admin" in the username field
And I type "Admin@123" in the password field
And I click the Log in button

# Declarative: describes the behaviour
When I log in as the admin user
```

Prefer declarative steps. They are easier to read, they survive a redesign of the page, and they keep passwords out of the feature file.

---

## 3. Step definitions

### Q12. How does Cucumber match a step to a method?

It compares the step's text with the expression in each `@Given`, `@When` or `@Then` annotation found on the glue path.

| Result | What happens |
|---|---|
| One match | The method runs |
| No match | The step is undefined, and the scenario fails |
| Several matches | Cucumber reports an ambiguous step, and the scenario fails |

### Q13. What is glue?

The package where Cucumber looks for step definitions, hooks and parameter types.

**In this repo:** `cucumber.glue=org.thementorleague.bdd` in `junit-platform.properties`. A wrong glue path is a common reason for undefined steps.

### Q14. What is the difference between Cucumber expressions and regular expressions?

Cucumber expressions are simpler, with built-in types such as `{string}`, `{int}` and `{word}`. `(s)` marks optional text, so this matches both "error" and "errors":

```java
@Then("I see the login error(s):")
```

Regular expressions still work, and suit patterns that Cucumber expressions can't describe.

### Q15. What is a custom parameter type?

It converts text in a step into your own object.

```java
@ParameterType("admin|student|locked")
public User user(String role) {
    return User.withRole(role);
}

@When("I log in as the {user} user")
public void logInAs(User user) { ... }
```

A role outside the list, such as "the manager user", gives an undefined step.

**In this repo:** `ParameterTypes`.

### Q16. How do you read a data table in Java?

Cucumber converts it to the type of the last parameter:

| Parameter type | Good for |
|---|---|
| `List<String>` | One column |
| `List<Map<String, String>>` | A table with a header row |
| `Map<String, String>` | Two columns of keys and values |
| `DataTable` | When you want to convert it yourself |

**In this repo:** `LoginSteps.seeLoginErrors(List<String> expectedErrors)`.

### Q17. Where should assertions go?

In the `Then` steps. Page objects return a `Locator`, and the step asserts on it, which keeps Playwright's retrying assertions.

```java
assertThat(loginPage().message()).hasText(expectedMessage);
```

### Q18. Should step classes contain locators?

No. A step should read like a short summary: call the page object, then check the result. If the page changes, only the page object should change.

### Q19. Should one step definition call another?

Not through Gherkin text. If two steps need the same code, share a normal Java method. In this repo, `seeLoginError` calls `seeLoginErrors` directly as a Java method.

### Q20. How should step classes be organised?

By business area, such as `LoginSteps` and `DashboardSteps`, and not one class per feature file. Any feature can then reuse any step. `dashboard.feature` uses steps from both classes.

---

## 4. Hooks

### Q21. Which hooks does Cucumber have?

| Hook | Runs |
|---|---|
| `@BeforeAll` / `@AfterAll` | Once for the whole run. Must be `static` |
| `@Before` / `@After` | Around every scenario, including each Examples row |
| `@BeforeStep` / `@AfterStep` | Around every step |

### Q22. Why must you check the import on `@Before`?

JUnit 4 has annotations with the same names. If you import `org.junit.Before`, Cucumber ignores the method and the browser never opens. The right import is `io.cucumber.java.Before`.

### Q23. In what order do several hooks run?

`@Before` hooks run from the lowest `order` to the highest. `@After` hooks run the other way round. The default is 10000.

### Q24. How do you run a hook only for some scenarios?

Give it a tag expression, for example `@Before("@admin")`.

### Q25. Does `@After` run if a step fails?

Yes. It also runs if a `@Before` hook fails. That is why `Hooks.closeBrowser` checks `browser.isOpen()` before it takes a screenshot: the browser may not have launched.

### Q26. How do you know in `@After` whether the scenario failed?

Add a `Scenario` parameter and call `scenario.isFailed()`. The same object can attach files to the report:

```java
scenario.attach(browser.screenshot(), "image/png", "Screenshot at failure");
```

---

## 5. Sharing state and dependency injection

### Q27. How do you share data between step classes?

With dependency injection. Two classes that ask for the same type in their constructors get the same object.

```java
public LoginSteps(BrowserSession browser, ScenarioContext context) { ... }
public DashboardSteps(BrowserSession browser, ScenarioContext context) { ... }
```

`LoginSteps` saves the current user in `ScenarioContext`, and `DashboardSteps` reads it to check the name on the dashboard.

### Q28. What does PicoContainer do?

It creates the step and hook classes, and the objects their constructors need. It makes new objects for each scenario, so nothing leaks into the next one. Adding the `cucumber-picocontainer` dependency is enough: no configuration is needed.

### Q29. Why not use static fields?

Static fields are shared by the whole JVM. Parallel scenarios would overwrite each other's browser, and old values would stay for the next scenario.

### Q30. Why is there no ThreadLocal in this framework?

The TestNG project needs it because parallel test methods share one test object. Here, each scenario gets its own objects from PicoContainer and runs on one thread, so a normal field is safe.

### Q31. Why do the step classes create page objects in a method and not in the constructor?

```java
private LoginPage loginPage() {
    return new LoginPage(browser.page());
}
```

The page exists only after the `@Before` hook has run. Creating page objects on use means the code doesn't depend on when PicoContainer creates the step class. It costs very little, because a `Locator` is only a description of how to find an element.

### Q32. Should scenarios depend on each other?

No. Each scenario should set up what it needs, so it can run alone, in any order and in parallel. The logout scenario does its own login.

---

## 6. Runner, JUnit and tags

### Q33. What does the runner class do?

It gives Maven a test class to find, and tells the JUnit Platform to run Cucumber on the feature files.

```java
@Suite
@IncludeEngines("cucumber")
@SelectPackages("features")
public class RunCucumberTest {
}
```

### Q34. How is this different from a JUnit 4 runner?

| JUnit 4 | JUnit 5 |
|---|---|
| `@RunWith(Cucumber.class)` | `@Suite` and `@IncludeEngines("cucumber")` |
| `@CucumberOptions(...)` | `junit-platform.properties` or `@ConfigurationParameter` |
| `cucumber-junit` | `cucumber-junit-platform-engine` |

Many projects still use the JUnit 4 style, so know both.

### Q35. How do tags work?

Put a tag on a feature, scenario or Examples table. Scenarios inherit the tags of their feature. Then filter with an expression:

```
./mvnw test -Dcucumber.filter.tags="@login and not @smoke"
```

Expressions support `and`, `or`, `not` and brackets.

### Q36. What happens if the tag filter matches nothing?

By default every scenario is skipped and the build passes, which hides a misspelt tag in CI. This happened while building this repo.

**In this repo:** `Hooks.failIfNothingRan()` is an `@AfterAll` hook that fails the build if no scenario started.

### Q37. Why does this repo use Cucumber 7 and not 8?

Cucumber 8 is built against JUnit 6, which needs Java 17. This project targets Java 11, so it uses Cucumber 7 with JUnit 5. Check compatibility before upgrading a major version.

---

## 7. Framework design and configuration

### Q38. Walk me through your framework.

This is usually the first question. Aim for about two minutes, in this order: purpose, stack, layers, how a test runs, what makes it reliable, and how it runs in CI. A model answer:

> It's a BDD framework for UI and API tests, written in Java 11 with Playwright, Cucumber 7 and JUnit 5, built with Maven.
>
> Scenarios are written in Gherkin feature files in business language, such as "Given I am logged in as the admin user". Step definitions turn each step into calls on page objects, and the page objects hold the locators and actions for each screen. They share a `BasePage` with helpers for waits, dialogs, frames, downloads and assertions. For APIs there's an `ApiClient`, and a `DatabaseClient` for checking data with JDBC.
>
> Each scenario gets its own Playwright, browser, context and page in a `BrowserSession`. PicoContainer creates it and shares it between the hooks and step classes, so there are no static or ThreadLocal fields, and scenarios run in parallel on a thread pool through the JUnit Platform.
>
> Settings come from properties files per environment, overridden by `-D` options or `TEST_` environment variables, so CI can supply passwords from its secret store. Users are named by role in the feature files, never by password.
>
> To save time, a scenario that isn't about login starts from a saved login state instead of the login form. API-only scenarios never launch a browser.
>
> When a scenario fails, the hooks attach a screenshot to the Cucumber HTML report and save a Playwright trace. GitHub Actions runs the suite on Chromium and Firefox at the same time, filtered by tag, and keeps the reports and traces of every run.

Be ready to open any part you mention. The usual follow-ups are on parallel execution (section 8), CI (section 9) and failures (section 10).

**The layers**

```
Feature files (Gherkin)                    what the system should do
        ↓
Step definitions  ──  ScenarioContext       turn steps into calls; share data between steps
        ↓
Page objects (BasePage)   ApiClient   DatabaseClient        how to do it
        ↓                     ↓             ↓
Playwright browser     Playwright HTTP     JDBC
        ↑
BrowserSession  ←  Hooks: open, save evidence, close          one per scenario
LoginStateCache, ConfigReader, BrowserFactory                 shared support
```

Each layer knows only about the one below it. You could replace Cucumber without changing the page objects.

**What the suite covers**

| Feature | Scenarios | What they prove |
|---|---|---|
| `login.feature` | 6: valid login, logout, empty form, wrong password and unknown user (one outline, 2 rows), locked account | The login form accepts and refuses the right people, with the right messages |
| `dashboard.feature` | 3: admin sees admin tools, student doesn't, dashboard needs a login | What each role sees, and that the dashboard is protected. Starts from a saved login |
| `api.feature` | 4: three pages online (one outline, 3 rows), unknown page returns 404 | The site responds, without a browser |

That's 13 scenarios, tagged `@smoke` (the two most important) and `@regression` (all), plus `@login`, `@dashboard` and `@api`. Next to them, `APITest` (51 checks against reqres.in) and `DBTest` (54 checks with JDBC) show the API and database operations on their own.

### Q39. Why are page objects in `src/main/java` and steps in `src/test/java`?

The Cucumber dependencies have `test` scope, so only code in `src/test/java` can use them. Keeping page objects in `src/main/java` guarantees they never depend on Cucumber, and lets other projects reuse them.

### Q40. How do you run against different environments?

Each environment has its own file, such as `config/practice.properties`, chosen with `-Denv=practice`. `default.properties` holds the values they share. `ConfigReader` looks in this order: system property, environment variable, environment file, defaults.

### Q41. How do you keep passwords out of the framework?

- Feature files name a role, such as "the admin user", and never a real password.
- `ConfigReader` reads an environment variable such as `TEST_USER_ADMIN_PASSWORD` before the file, so CI can supply it from its secret store.

The passwords in `practice.properties` are public dummy logins.

### Q42. Why do the environment variables start with `TEST_`?

To avoid clashes with variables the system already sets. For example, Windows sets `USERNAME` to the name of the person logged in.

### Q43. Which design patterns does this framework use?

| Pattern | Where |
|---|---|
| Page Object Model | `LoginPage`, `DashboardPage`, sharing `BasePage` |
| Factory | `BrowserFactory` launches the browser named in the config |
| Dependency injection | PicoContainer supplies `BrowserSession` and `ScenarioContext` |
| Facade, or wrapper | `ApiClient` and `DatabaseClient` hide Playwright's HTTP and JDBC details behind a few methods |
| Lazy initialisation | `BrowserSession` launches the browser only when a step first needs it |
| Cache | `LoginStateCache` logs each user in once per run and reuses the result |
| Builder, or fluent options | Playwright's options, such as `new LaunchOptions().setHeadless(true).setSlowMo(500)` |

---

## 8. Parallel execution

### Q44. How do scenarios run in parallel?

The Cucumber JUnit engine runs them on a pool of threads. These settings are in `pom.xml`:

```
cucumber.execution.parallel.enabled=true
cucumber.execution.parallel.config.strategy=fixed
cucumber.execution.parallel.config.fixed.parallelism=${threads}
cucumber.execution.parallel.config.fixed.max-pool-size=${threads}
```

Scenarios and Examples rows run in parallel. The steps inside one scenario always run in order.

### Q45. What makes it safe?

Playwright objects must be used on the thread that created them. Each scenario has its own `Playwright`, browser, context and page in `BrowserSession`, and no Playwright object is ever static.

The one static field is in `LoginStateCache`: a `ConcurrentHashMap` of saved login files, shared on purpose so each user logs in only once per run. It holds file paths, not browsers, and `computeIfAbsent` makes sure that when two scenarios ask for the same user at once, one logs in and the other waits for its file.

Test data must be separate too. Two scenarios that change the same account can break each other, even with separate browsers.

### Q46. How do you stop some scenarios running at the same time?

| Need | Use |
|---|---|
| A scenario must run completely alone | Tag it `@isolated` and set `cucumber.execution.exclusive-resources.isolated.read-write=org.junit.platform.engine.support.hierarchical.ExclusiveResource.GLOBAL_KEY` |
| Scenarios share one resource | Use the same setting with your own tag and resource name |

This repo doesn't need it, because its scenarios don't change shared data.

### Q47. Do more threads always make the run faster?

No. These are the measured averages for this repo's 13 scenarios, three runs each, on one machine:

| Threads | Time |
|---|---|
| 1 | 13.9 s |
| 3 | 6.5 s |
| 6 | 5.9 s |

Three threads halve the time, and six save little more. The run is short, each scenario launches its own browser, and the slowest scenario sets a floor no number of threads can go below. On a CI machine with 2 to 4 cores, more threads than cores usually makes things slower.

---

## 9. CI and the JUnit Platform

### Q48. What is the JUnit Platform, and how does `mvn test` end up running Cucumber?

The JUnit Platform is the part of JUnit 5 that launches tests. It doesn't run tests itself: it hands them to **engines**. JUnit Jupiter (`@Test`) is one engine, Cucumber is another, and the suite engine runs other engines as a group.

The chain in this repo:

1. Maven's Surefire plugin starts the JUnit Platform.
2. Surefire is told to use only the `junit-platform-suite` engine (`includeJUnit5Engines` in `pom.xml`).
3. The suite engine finds `RunCucumberTest`, which says `@IncludeEngines("cucumber")` and `@SelectPackages("features")`.
4. The Cucumber engine reads the feature files from that package and the settings from `junit-platform.properties`, and runs each scenario as a test.

**In this repo:** `RunCucumberTest`, the Surefire section of `pom.xml`, and `junit-platform.properties`.

### Q49. Why is Surefire limited to the suite engine?

Without it, Surefire would also start the Cucumber engine directly, and every scenario would run twice: once through the suite and once on its own.

### Q50. Where do the settings live, and which one wins?

| Place | Holds | Priority |
|---|---|---|
| `configurationParameters` in Surefire's section of `pom.xml` | Parallel settings | Highest |
| `-D` options, such as `-Dcucumber.filter.tags=@smoke` | Anything you choose at run time | Middle |
| `junit-platform.properties` | Glue, report plugins, naming. Also read by the IDE | Lowest |

That order has a trap: a `-D` option can't change a setting that `pom.xml` passes. Running with `-Dcucumber.execution.parallel.enabled=false` still runs in parallel. Measured here, it took 6.6 s, the same as with 3 threads, against 13.9 s with one. That's why the thread count goes through the Maven property `${threads}`: `-Dthreads=1` changes the value `pom.xml` passes.

### Q51. What is the difference between the fixed and dynamic strategies?

`fixed` uses exactly the number of threads you set (`parallelism`). `dynamic` multiplies the machine's processor count by a factor, so the same setting gives 4 threads on one machine and 16 on another. This repo uses `fixed`, so a run behaves the same on a laptop and in CI, and sets `max-pool-size` to the same number so the pool never grows beyond it.

### Q52. Walk me through the CI pipeline.

`.github/workflows/tests.yml` runs on GitHub Actions:

| Part | What it does |
|---|---|
| Triggers | Pull requests run `@smoke`. Pushes to `main` and the nightly schedule (01:30 UTC) run `@regression`. A manual run (`workflow_dispatch`) uses the tag expression you type |
| Matrix | Two jobs at the same time on separate machines: `chromium` and `firefox` |
| `fail-fast: false` | A failure in one browser doesn't cancel the other, so you see both results |
| Java | Temurin 17, with Maven's downloads cached between runs |
| Browser install | Installs only that job's browser, with `--with-deps` for the Linux libraries it needs |
| Run | `./mvnw -B test -Dbrowser=<matrix browser> -Dcucumber.filter.tags=<tags>`, headless, 3 threads, with passwords from repository secrets |
| Results | Uploads the Cucumber reports, traces and Surefire reports, even when the run fails (`if: always()`) |
| Limits | `permissions: contents: read`, and a 20-minute timeout so a hung run can't block the queue |

### Q53. How many tests run at the same time in CI?

Two levels multiply: each matrix job runs on its own machine, and inside each job 3 scenarios run at once. So 2 browsers × 3 threads = 6 scenarios at a time, on two machines.

### Q54. The suite grows to 2,000 scenarios. How do you keep CI fast?

Split it across machines, called **sharding**. Add matrix jobs that each run part of the suite, by tag (`@login`, `@checkout`) or by folder of feature files, and combine their reports at the end. Also run only `@smoke` on pull requests and the full regression on a schedule, start from saved logins, create data through APIs, and look for the slowest scenarios before adding machines.

### Q55. How would you run smoke tests on every pull request and the full regression nightly?

Add a schedule trigger, and choose the tags from what started the run. From `.github/workflows/tests.yml`:

```yaml
on:
  push:
    branches: [main]
  pull_request:
  schedule:
    - cron: "30 1 * * *"         # 01:30 UTC every day
  workflow_dispatch:
    inputs:
      tags:
        default: "@regression"

# in the run step:
env:
  TAGS: ${{ inputs.tags || (github.event_name == 'pull_request' && '@smoke') || '@regression' }}
```

The expression reads left to right: the typed-in tags for a manual run, otherwise `@smoke` for a pull request, otherwise `@regression`. The tags go through an environment variable rather than straight into the script, so text typed into the manual run can't become a shell command.

Things to know about schedules: the time is always UTC; GitHub runs them only from the default branch and may start them a few minutes late, especially on the hour, which is why this one runs at :30; and in a public repository they stop after 60 days without activity. When a scheduled run fails, GitHub emails the person who last changed the schedule.

### Q56. How does CI get passwords without them being in the code?

Store them as repository secrets in GitHub (Settings > Secrets and variables > Actions), and pass them as environment variables, which `ConfigReader` reads before the properties files. From `.github/workflows/tests.yml`:

```yaml
env:
  TEST_USER_ADMIN_PASSWORD: ${{ secrets.TEST_USER_ADMIN_PASSWORD }}
  TEST_USER_STUDENT_PASSWORD: ${{ secrets.TEST_USER_STUDENT_PASSWORD }}
  TEST_USER_LOCKED_PASSWORD: ${{ secrets.TEST_USER_LOCKED_PASSWORD }}
```

There's a trap. A secret that isn't defined doesn't leave the variable unset: it sets it to an empty string. Pull requests from forks never receive secrets, so they always get empty strings. `ConfigReader` treats an empty variable as not set and falls back to the properties file. Without that, every such run would fail with "Missing config value".

GitHub masks secret values in the logs. Traces and screenshots aren't masked, though, and can show what was typed, so treat uploaded results as sensitive on a real project.

### Q57. How many threads should CI use?

Start with the number of cores on the runner: GitHub's standard Linux runners have 2 to 4, depending on the plan. Each browser also needs memory, often several hundred MB. Measure, as in question 47, and pick the point where more threads stop helping.

### Q58. CI passed, but ran no tests. How can that happen, and how do you prevent it?

A misspelt tag in the manual trigger matches nothing, every scenario is skipped, and the build is green. `Hooks.failIfNothingRan()` fails the build when no scenario started (question 36).

---

## 10. Reports and debugging

### Q59. Which reports does this framework create?

| File | Use |
|---|---|
| `target/cucumber/report.html` | For people, with screenshots of failures |
| `target/cucumber/report.json` | For other tools that read Cucumber results |
| `target/cucumber/rerun.txt` | The location of each failed scenario |
| `target/surefire-reports/*.xml` | For CI tools |

### Q60. What is saved when a scenario fails?

A screenshot in the HTML report, and a Playwright trace in `target/traces`. The trace shows every action with page snapshots, so you can see what happened before the failure. Both can contain sensitive data, so handle them carefully on real projects.

### Q61. How do you rerun only the failed scenarios?

```
./mvnw test -Dcucumber.features="$(paste -sd, target/cucumber/rerun.txt)"
```

Use this to investigate, not to turn a red build green. A scenario that passes only on the second try is still a problem.

### Q62. How do you read the logs of parallel scenarios?

Their lines are mixed together, so each line needs the scenario's name. `Hooks` puts it in the logging context (MDC), and `logback-test.xml` prints it:

```
12:53:35.569 INFO  [A student does not see the admin tools] Started
```

---

## 11. Scenario questions

### Q63. Your steps show as undefined, but the methods exist. What do you check?

1. The glue package in `junit-platform.properties`.
2. The exact text of the step, including quotes and spaces.
3. The parameter: a custom type such as `{user}` accepts only its listed values.
4. Whether the code was compiled after the last change.

### Q64. Scenarios pass alone but fail in parallel. What could be wrong?

1. A static field holding the browser, page or test data.
2. Two scenarios using the same account or record.
3. A scenario that relies on another one running first.
4. Too many browsers for the machine. Try fewer threads.

### Q65. A feature file has 40 steps in one scenario. What would you do?

Look for imperative steps and replace them with declarative ones. Then check whether it tests several behaviours, and split it so each scenario checks one. Move data setup to an API call if the application has one.

### Q66. How would you add a new page to this framework?

1. Write the scenario in a feature file.
2. Create a page class that extends `BasePage`.
3. Add a step class that takes `BrowserSession` in its constructor.
4. Run it by tag, then run the full suite.

### Q67. How would you improve this framework next?

Three earlier answers here are now built: scenarios start from a saved login (`LoginStateCache`), `ApiClient` can create test data, and CI runs `@smoke` on pull requests and `@regression` nightly (question 55). Reasonable next steps:

- Reuse one browser per thread, with a new context per scenario, to cut launch time
- Add a report with history, such as Allure
- Add accessibility checks with axe-core
- Keep video for failed scenarios, next to the trace
- Turn `APITest` and `DBTest` into Cucumber scenarios, so CI runs them

---

### Q68. A scenario fails about one run in ten. How do you find the cause?

Collect the traces of several failed runs and compare them with a passing one: the trace shows what the page looked like at each step. The usual causes are a fixed wait, a check that reads the page once (`isVisible()`) instead of a retrying assertion, an action before the page's scripts have loaded, data shared with another scenario, or a slow dependency. Fix the cause. Don't add retries or longer timeouts to hide it.

**In this repo:** `LoginPage.open()` waits for the full page load before typing, because the form's submit handler is attached by a script. Without that wait, a fast test could submit the form before the script was ready, and the click would do nothing.

### Q69. Tests pass on your machine but fail in CI. What is different?

Check, in order: the browser (CI installs its own), headless mode, the screen size, speed (CI machines are slower, and parallel jobs share them), the time zone and language, test data that other runs also use, network access to the environment, and secrets missing from CI. Reproduce locally with `-Dheadless=true -Dthreads=3` and the same browser, then open the CI trace from the uploaded results.

### Q70. A developer renames a button, and 50 scenarios fail. What does that say about the framework?

Nothing bad, if the fix is one line: the locator lives once, in its page object, and every scenario goes through it. If the locator is repeated in steps or scenarios, move it into the page object. Prefer locators based on the role and visible name, or a `data-testid` agreed with the developers, which change less than CSS classes.

### Q71. A service your tests depend on is down or rate-limited. What do you do?

Make the test say so clearly instead of failing as if the product were broken, and don't let one outside service fail the whole build. While building this repo, reqres.in answered "429 Too Many Requests" after its daily limit of 40 requests from one address. `APITest` now reports that as a rate limit, with reqres's own explanation. For the longer term: use your own key, mock the service in UI tests with `page.route`, and keep tests that need the real service in a separate tag.

### Q72. Two matrix jobs run at the same time against the same environment. Can they break each other?

Yes, if they change the same data, for example both logging in as one user on a site that allows only one session, or both editing the same record. Give each job its own users, or data with a unique suffix. In this repo they don't interfere, because the practice site keeps logins in the browser, not on a server.

### Q73. The full suite takes 40 minutes. Where do you start?

Measure first: find the slowest scenarios in the Surefire reports. Then, in order of effect: set up data and logins through APIs instead of the UI, run independent scenarios in parallel, split across CI machines, and move checks that don't need a browser to API tests. Finally, look for scenarios that test the same thing twice.

---

## 12. Practice tasks

The practice page is at <https://hiraanachwani.com/practice/login>.

1. Add a scenario for the `slow` user, who takes 3 seconds to log in, without a fixed wait. You will need a new role in the config and in `ParameterTypes`.
2. Add a scenario for the Show password button.
3. After logging out, press Back and check that the dashboard doesn't open.
4. Add an `Examples` row for a correct username with the password in the wrong case.
5. Add a tagged hook that runs only for `@dashboard` scenarios and writes a log line.
6. Break a locator on purpose, then find the cause using only the report and the trace.
7. Add a second schedule that runs `@smoke` every hour during working hours, Monday to Friday, without changing what pull requests run.
8. Add a third matrix job for `webkit` and see which scenarios behave differently.
9. Practise question 38 out loud, then time yourself: under three minutes, and you can open every file you mention.
