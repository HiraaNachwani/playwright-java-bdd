# Playwright with Java: Operations Guide and Interview Questions

This guide explains every everyday Playwright operation, plus the API and database checks that go with UI tests: what it does, how to write it in plain Playwright, which helper in this framework wraps it, and the mistakes people make with it. Each section ends with the interview questions it usually leads to.

The code samples are Java 11 and Playwright 1.65.

**How this fits with the other files**

- `src/test/java/org/thementorleague/bdd/backbase/Interview.java` is the scratch file of raw operations this guide grew from.
- `APITest.java` and `DBTest.java`, next to `Interview.java`, run every API and database operation in sections 23 and 24.
- `src/main/java/org/thementorleague/pages/BasePage.java` wraps each operation as a helper. The "In this repo" line in each section names it.
- `docs/Playwright-Java-BDD-Interview-Questions.md` covers Cucumber, Gherkin, hooks and parallel runs. This guide covers Playwright itself.

**Topics**

1. [The object model: Playwright, Browser, Context, Page](#1-the-object-model)
2. [Launch and context options](#2-launch-and-context-options)
3. [Timeouts and auto-waiting](#3-timeouts-and-auto-waiting)
4. [Locators](#4-locators)
5. [Navigation](#5-navigation)
6. [Clicks and mouse actions](#6-clicks-and-mouse-actions)
7. [Text input and the keyboard](#7-text-input-and-the-keyboard)
8. [Checkboxes, radio buttons and dropdowns](#8-checkboxes-radio-buttons-and-dropdowns)
9. [Reading values from the page](#9-reading-values-from-the-page)
10. [Explicit waits](#10-explicit-waits)
11. [Lists and dynamic (AJAX) content](#11-lists-and-dynamic-ajax-content)
12. [Frames](#12-frames)
13. [Shadow DOM](#13-shadow-dom)
14. [Tabs, popups and windows](#14-tabs-popups-and-windows)
15. [Alerts, confirms and prompts](#15-alerts-confirms-and-prompts)
16. [File uploads](#16-file-uploads)
17. [File downloads](#17-file-downloads)
18. [Running JavaScript](#18-running-javascript)
19. [Screenshots, video and tracing](#19-screenshots-video-and-tracing)
20. [Assertions](#20-assertions)
21. [Network: waiting, mocking and blocking](#21-network-waiting-mocking-and-blocking)
22. [Cookies, storage and saved login](#22-cookies-storage-and-saved-login)
23. [API testing](#23-api-testing)
24. [Database verification](#24-database-verification)
25. [Debugging tools](#25-debugging-tools)
26. [Mixed interview questions](#26-mixed-interview-questions)
27. [Practice tasks](#27-practice-tasks)

---

## 1. The object model

Playwright has four main objects, each made from the one before it:

| Object | What it is | How you get it |
|---|---|---|
| `Playwright` | The connection to the Playwright driver process | `Playwright.create()` |
| `Browser` | One running browser (Chromium, Firefox or WebKit) | `playwright.chromium().launch(...)` |
| `BrowserContext` | A separate, incognito-like profile: its own cookies, storage and cache | `browser.newContext(...)` |
| `Page` | One tab inside a context | `context.newPage()` |

```java
Playwright playwright = Playwright.create();
Browser browser = playwright.chromium().launch();
BrowserContext context = browser.newContext();
Page page = context.newPage();
page.navigate("https://hiraanachwani.com");
// ...
playwright.close(); // closes the browser, contexts and pages too
```

**In this repo:** `BrowserSession` creates one `Playwright` per scenario and starts the browser and page only when a step needs them.

**Interview questions**

**Q1. What is a BrowserContext, and why does it matter?**
A context is an isolated browser profile. Two contexts in the same browser share nothing: cookies, local storage and cache are separate. Creating a context takes milliseconds, while launching a browser takes about a second, so the usual pattern is one browser and a fresh context per test. That gives each test a clean state cheaply.

**Q2. Is Playwright for Java thread-safe?**
No. Each `Playwright` object and everything made from it must be used from one thread. For parallel tests, give each thread its own `Playwright`. This framework does that per scenario, so it needs no `ThreadLocal`.

**Q3. What is the difference between `page.close()`, `context.close()`, `browser.close()` and `playwright.close()`?**
Each closes that object and everything under it. `playwright.close()` is enough on its own at the end, but closing the context first is where traces and videos get saved, so close it explicitly when you record them.

---

## 2. Launch and context options

Options that apply to the whole browser go on `LaunchOptions`. Options for one profile go on `NewContextOptions`.

```java
BrowserType.LaunchOptions launch = new BrowserType.LaunchOptions()
        .setHeadless(false)       // show the window
        .setSlowMo(500)           // pause 500 ms between actions, for demos
        .setChannel("chrome")     // use installed Chrome instead of bundled Chromium
        .setArgs(List.of("--start-maximized"));

Browser.NewContextOptions contextOptions = new Browser.NewContextOptions()
        .setViewportSize(1920, 1080)
        .setIgnoreHTTPSErrors(true)        // accept self-signed certificates
        .setLocale("en-GB")
        .setTimezoneId("Europe/London")
        .setGeolocation(51.5, -0.12)
        .setPermissions(List.of("geolocation"))
        .setUserAgent("...")
        .setRecordVideoDir(Paths.get("target/videos"));
```

**Maximising the window.** Chromium only knows the American spelling, `--start-maximized`. It silently ignores switches it doesn't recognise, so `--start-maximised` does nothing. Playwright also gives every context a fixed 1280×720 viewport, so the page stays that size even in a maximised window. Pass `setViewportSize(null)` to let the page follow the window. On macOS, Chromium often ignores `--start-maximized`, so set a size instead: `--window-size=1920,1080`.

**In this repo:** `BrowserFactory` reads `browser`, `headless` and `slowMo` from config. `BrowserSession` sets the viewport.

**Interview questions**

**Q4. Why doesn't `--start-maximized` make the page fill the screen?**
Because the context still has the default 1280×720 viewport. Pass `setViewportSize(null)`, and check the spelling, since misspelled switches are ignored without an error.

**Q5. What is the difference between `chromium`, `setChannel("chrome")` and `setChannel("msedge")`?**
`chromium` is the open-source build Playwright downloads and pins to its version. A channel uses the branded browser installed on the machine. Use a channel when you must test exactly what users run, for example for codecs that only Chrome has.

**Q6. How do you test a mobile layout?**
Set the context's viewport, user agent, `setIsMobile(true)`, `setHasTouch(true)` and `setDeviceScaleFactor`. Playwright for Java has no built-in device list like the JavaScript `devices` object, so you set these values yourself.

---

## 3. Timeouts and auto-waiting

Before every action, Playwright waits until the element is ready. For `click`, the element must be attached, visible, stable (not animating), enabled, and not covered by another element. For `fill`, it must also be editable. You almost never need a sleep.

| Timeout | Default | Change it with |
|---|---|---|
| Actions (click, fill...) | 30 s | `page.setDefaultTimeout(ms)` or `new Locator.ClickOptions().setTimeout(ms)` |
| Navigation | 30 s | `page.setDefaultNavigationTimeout(ms)` |
| Assertions | 5 s | `PlaywrightAssertions.setDefaultAssertionTimeout(ms)` |

```java
page.setDefaultTimeout(60_000);
page.setDefaultNavigationTimeout(90_000);
```

**Interview questions**

**Q7. What is auto-waiting?**
Playwright retries the actionability checks until they pass or the timeout ends, then acts. It replaces most explicit waits you'd write in Selenium.

**Q8. Why is `page.waitForTimeout(3000)` bad?**
It always waits the full time. When the page is faster, the test is slow; when it's slower, the test fails anyway. Wait for a condition instead: an assertion, `locator.waitFor`, `waitForURL` or `waitForResponse`.

**Q9. A click fails with "element is not stable" or "another element would receive the click". What does that mean?**
The first means the element was still moving, for example during an animation. The second means something covers it, such as a spinner, cookie banner or modal. Wait for the overlay to go away (`waitForHidden`) or close it. Use `setForce(true)` only if a real user could click it too.

---

## 4. Locators

A `Locator` is a recipe for finding elements, not an element. Playwright runs the recipe again each time you use it, so a locator never goes stale the way a Selenium `WebElement` does.

Prefer locators the user can see, in this order:

```java
page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log in")); // best
page.getByLabel("Username");
page.getByPlaceholder("Search");
page.getByText("login flow");
page.getByTestId("login-errors");    // data-testid, a stable contract with developers
page.locator("#login-form .error");  // CSS
page.locator("//button[@type='submit']"); // XPath, last resort
```

Narrowing and combining:

```java
Locator rows = page.locator("table tr");
rows.filter(new Locator.FilterOptions().setHasText("Admin"));                       // rows that contain text
rows.filter(new Locator.FilterOptions().setHas(page.getByRole(AriaRole.CHECKBOX))); // rows that contain an element
rows.first(); rows.last(); rows.nth(2);                                            // by position, 0-based
page.getByTestId("menu").getByRole(AriaRole.LINK);                                 // chained: search inside
button.or(link);                                                                    // either one
```

**Strict mode.** An action on a locator that matches more than one element throws an error instead of picking the first. That catches tests that click the wrong thing. Narrow the locator, or say which one you mean with `first()` or `nth()`.

**In this repo:** `testId`, `button`, `link`, `byRole`, `byLabel`, `byText`, `byPlaceholder`, `css`, `itemWithText`. Page objects keep their locators as fields, created in the constructor.

**Interview questions**

**Q10. What is the difference between a Locator and an ElementHandle?**
An `ElementHandle` points at one DOM node found at one moment. If the page re-renders, it goes stale. A `Locator` searches again on every use and auto-waits. Playwright discourages `ElementHandle`.

**Q11. Why prefer `getByRole` over CSS or XPath?**
It finds elements the way users and screen readers do, by role and accessible name. It survives markup and class-name changes, and a failing role locator often points to a real accessibility bug.

**Q12. What is strict mode?**
Actions require exactly one match. With several matches Playwright throws and lists them, rather than guessing.

**Q13. Can you create a locator before the element exists?**
Yes. Creating a locator does nothing. The search happens when you act on it or assert on it. That's why page objects can build every locator in their constructor.

---

## 5. Navigation

```java
page.navigate("https://hiraanachwani.com/practice/");
page.waitForURL("**/practice/login");          // glob; also accepts a Pattern
page.reload();
page.goBack();
page.goForward();
page.waitForLoadState(LoadState.NETWORKIDLE);   // no requests for 500 ms
String title = page.title();
String url = page.url();
```

`navigate` waits for the `load` event by default. Change that with `new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED)`.

**In this repo:** `navigateTo(path)` adds `baseUrl` from config. Also `waitForPath`, `reload`, `goBack`, `goForward`, `waitForNetworkIdle`, `title`, `currentUrl`.

**Interview questions**

**Q14. What are `load`, `domcontentloaded` and `networkidle`?**
`domcontentloaded`: the HTML is parsed. `load`: images, scripts and styles have loaded too. `networkidle`: no network traffic for 500 ms. Avoid relying on `networkidle` in general, because pages that poll or stream never become idle. Wait for the element or response you need instead.

**Q15. After clicking a link, how do you wait for the next page?**
`page.waitForURL("**/next-path")`, or assert on something on the new page. Both wait. In this repo, `LoginPage.open()` uses `waitForPath`, so the form's script has loaded before the test types.

---

## 6. Clicks and mouse actions

```java
locator.click();
locator.dblclick();
locator.click(new Locator.ClickOptions().setButton(MouseButton.RIGHT));
locator.click(new Locator.ClickOptions().setModifiers(List.of(KeyboardModifier.SHIFT)));
locator.click(new Locator.ClickOptions().setForce(true));   // skip actionability checks
locator.hover();
locator.dragTo(target);
locator.scrollIntoViewIfNeeded();

// Low-level mouse, for sliders and canvas
BoundingBox box = locator.boundingBox();
page.mouse().move(box.x + box.width / 2, box.y + box.height / 2);
page.mouse().down();
page.mouse().move(box.x + 200, box.y, new Mouse.MoveOptions().setSteps(10));
page.mouse().up();
page.mouse().wheel(0, 500);   // scroll down 500 px
```

The low-level mouse needs the order **move, down, move, up**. Calling `up()` before `down()`, or without moving, does nothing useful.

**In this repo:** `click`, `doubleClick`, `rightClick`, `forceClick`, `jsClick`, `hover`, `dragAndDrop`, `dragByOffset`, `scrollIntoView`, `scrollBy`.

**Interview questions**

**Q16. Do you need to scroll before clicking?**
No. Playwright scrolls the element into view itself before acting.

**Q17. `dragTo` doesn't work on a slider. What do you do?**
Use the low-level mouse with several `steps` in the move, so the page receives a series of mouse-move events the way it would from a real drag.

**Q18. When is a JavaScript click acceptable?**
Almost never in a UI test. `element.click()` from JavaScript skips every check, so the test can pass when a real user couldn't click. Use it only for something users genuinely can't reach, and say why in a comment.

---

## 7. Text input and the keyboard

```java
locator.fill("admin");                 // clears, then sets the value in one step
locator.clear();
locator.pressSequentially("admin",     // one key at a time, firing key events
        new Locator.PressSequentiallyOptions().setDelay(100));
locator.press("Enter");
locator.press("ControlOrMeta+A");      // Ctrl on Windows and Linux, Cmd on macOS

page.keyboard().press("Tab");          // whatever has focus
page.keyboard().down("Shift");         // hold
page.keyboard().up("Shift");           // release
page.keyboard().type("hello");
page.keyboard().insertText("你好");     // inserts without key events
```

**In this repo:** `fill`, `clear`, `typeSlowly`, `press`, `pressKey`, `withKeyHeld`. `withKeyHeld` always releases the key, even if the action fails.

**Interview questions**

**Q19. What is the difference between `fill` and `pressSequentially`?**
`fill` sets the whole value at once and fires a single input event. It's fast and right for almost every field. `pressSequentially` types key by key, for fields that react to each key, such as search suggestions or input masks.

**Q20. How do you select all text in a field on any operating system?**
Press `ControlOrMeta+A`.

**Q21. What is `type()`?**
The old name for typing key by key. On locators it's deprecated in favour of `pressSequentially`.

---

## 8. Checkboxes, radio buttons and dropdowns

```java
checkbox.check();               // does nothing if already ticked
checkbox.uncheck();
checkbox.setChecked(true);
radio.check();

// Native <select>
select.selectOption("uk");                                  // by value or visible text
select.selectOption(new SelectOption().setLabel("United Kingdom"));
select.selectOption(new SelectOption().setIndex(2));
select.selectOption(new String[] {"red", "blue"});          // multi-select

// Custom dropdown built from divs: it's not a <select>, so click it
page.getByRole(AriaRole.COMBOBOX).click();
page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName("United Kingdom")).click();
```

**In this repo:** `check`, `uncheck`, `setChecked`, `selectByValueOrText`, `selectByLabel`, `selectByIndex`, `selectMany`, `selectFromCustomDropdown`. `LoginPage.loginAndStayLoggedIn` ticks "Keep me logged in" with `check()`.

**Interview questions**

**Q22. Why use `check()` rather than `click()` on a checkbox?**
`click()` toggles, so it unticks a box that's already ticked. `check()` makes sure it ends up ticked, and fails if the page doesn't let it.

**Q23. `selectOption` fails on a dropdown. Why?**
It only works on a native `<select>`. Many design-system dropdowns are built from divs, so you click to open them and then click the option.

---

## 9. Reading values from the page

```java
String text = locator.innerText();            // visible text, as rendered
String raw = locator.textContent();           // all text, including hidden
String value = locator.inputValue();          // current value of an input
String href = locator.getAttribute("href");
List<String> all = locator.allInnerTexts();
int count = locator.count();
boolean visible = locator.isVisible();        // checks once, does not wait
```

These methods read the page **once**. `count()`, `isVisible()` and `allInnerTexts()` don't wait for anything, so the result can be wrong while the page is still loading. Use them to decide what to do next, never to check a result. To check a result, use an assertion (section 20), which retries.

**In this repo:** `text`, `allTexts`, `value`, `attribute`, `count`, `isVisibleNow`. The name `isVisibleNow` says that it doesn't wait.

**Interview questions**

**Q24. What is the difference between `innerText` and `textContent`?**
`innerText` returns what the user sees, with CSS applied. `textContent` returns all text nodes, including hidden ones and script contents.

**Q25. Why is `assertTrue(locator.isVisible())` flaky, and what do you use instead?**
`isVisible()` checks once, immediately. If the element appears 100 ms later, the test fails. `assertThat(locator).isVisible()` retries until it appears or the assertion timeout ends.

---

## 10. Explicit waits

Auto-waiting covers actions and assertions. Wait explicitly only for things Playwright can't know about, such as a spinner that must go away first.

```java
locator.waitFor(new Locator.WaitForOptions()
        .setState(WaitForSelectorState.VISIBLE)   // also HIDDEN, ATTACHED, DETACHED
        .setTimeout(2000));

page.waitForURL("**/dashboard");
page.waitForLoadState(LoadState.DOMCONTENTLOADED);
Response response = page.waitForResponse("**/api/users*", () -> button.click());
page.waitForCondition(() -> list.count() > 5);
```

**In this repo:** `waitForVisible`, `waitForHidden`, `waitForState`, `waitForResponse`.

**Interview questions**

**Q26. What states can `waitFor` wait for?**
`ATTACHED` (in the DOM), `DETACHED` (removed), `VISIBLE`, and `HIDDEN` (not visible, or not in the DOM).

**Q27. Why does `waitForResponse` take the action as a lambda?**
So it starts listening *before* the action runs. If you click first and wait afterwards, a fast response can arrive in between and the wait never sees it. `waitForDownload`, `waitForPopup`, `waitForFileChooser` and `context.waitForPage` follow the same pattern for the same reason.

---

## 11. Lists and dynamic (AJAX) content

To click an item in a list that loads in the background, describe the item and let Playwright wait for it. Don't loop over the list yourself.

```java
// Good: waits for a matching item to appear
page.locator("li").filter(new Locator.FilterOptions().setHasText("Option 3")).click();
page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName("Option 3")).click();

// Risky: count() doesn't wait, so it can see 0 items while the list is still loading
Locator items = page.locator("li");
for (int i = 0; i < items.count(); i++) {
    if (items.nth(i).innerText().equals("Option 3")) {
        items.nth(i).click();
        break;
    }
}
```

If you must loop, wait first: `assertThat(items.first()).isVisible()` or `assertThat(items).hasCount(10)`.

**In this repo:** `itemWithText(items, text)`.

**Interview questions**

**Q28. How do you handle an autocomplete list?**
Type with `pressSequentially` so the suggestions appear, then click the suggestion by role or text. The click waits for it to appear.

**Q29. How do you check every row of a table?**
`assertThat(page.locator("tbody tr")).hasCount(5)` for the count, and `assertThat(column).hasText(new String[] {...})` for the values in order. Both retry.

---

## 12. Frames

```java
// Preferred: FrameLocator, which waits for the frame and its content
FrameLocator frame = page.frameLocator("#payment-iframe");
frame.getByLabel("Card number").fill("4242 4242 4242 4242");

// Nested frames
page.frameLocator("#outer").frameLocator("#inner").getByText("Pay").click();

// From a locator that points at the <iframe> element
page.locator("#payment-iframe").contentFrame().getByRole(AriaRole.BUTTON).click();

// Frame objects, by name or URL: these don't wait and return null if not found
Frame byName = page.frame("payment");
Frame byUrl = page.frameByUrl(Pattern.compile(".*/checkout.*"));
```

**In this repo:** `frame(selector)` and `nestedFrame(selectors...)`.

**Interview questions**

**Q30. Do you need to switch into and out of frames like in Selenium?**
No. You build locators through a `FrameLocator`, and page-level locators keep working at the same time. There's no `switchTo().defaultContent()`.

**Q31. What is the difference between `FrameLocator` and `Frame`?**
A `FrameLocator` is a lazy recipe that waits for the frame. A `Frame` is the actual frame object at that moment. `page.frame(name)` returns `null` when the frame isn't there yet, which leads to a `NullPointerException`.

---

## 13. Shadow DOM

Web components hide their inner elements in a shadow root. Playwright's CSS and `getBy...` locators **enter open shadow roots automatically**, so no special code is needed:

```java
page.locator("my-login-form input[name=user]").fill("admin");
page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit")).click();
```

XPath does **not** enter shadow roots, and closed shadow roots can't be reached by any locator.

**Interview questions**

**Q32. How do you find an element inside a shadow DOM?**
With an ordinary CSS or role locator. Playwright pierces open shadow roots. In Selenium you'd call `getShadowRoot()` on the host first.

**Q33. Why does my XPath fail on a web component?**
XPath can't cross shadow boundaries. Use CSS or `getByRole`.

---

## 14. Tabs, popups and windows

```java
// The action opens a new tab: start listening first, then get the tab back
Page newTab = context.waitForPage(() -> page.getByText("Open in new tab").click());
newTab.waitForLoadState();
assertThat(newTab).hasTitle("Terms");

// The same for window.open popups started by this page
Page popup = page.waitForPopup(() -> page.getByText("Help").click());

List<Page> tabs = context.pages();
page.bringToFront();
newTab.close();
```

Don't call `context.newPage()` inside the lambda. That opens an extra blank tab, unrelated to the one the click opened.

**In this repo:** `openNewTab(action)`, `switchTo(page)`, `openTabs()`.

**Interview questions**

**Q34. How do you switch to a new tab?**
You don't need to switch. `waitForPage` returns the new `Page`, and you use that object. Each tab is its own `Page`.

**Q35. Does a new tab share the login?**
A tab in the same context shares cookies and `localStorage`, but each tab starts with empty `sessionStorage`. The practice login page shows exactly this: without "Keep me logged in", a new tab is logged out.

---

## 15. Alerts, confirms and prompts

Playwright **dismisses dialogs automatically** unless you register a handler. Register it **before** the action that opens the dialog, and answer it **once**.

```java
page.onceDialog(dialog -> {
    System.out.println(dialog.type() + ": " + dialog.message());
    dialog.accept();              // OK
    // or dialog.dismiss();       // Cancel
    // or dialog.accept("text");  // answer a prompt
});
page.getByText("Delete").click();
```

`onDialog` handles every dialog from now on, and `onceDialog` only the next one. Calling `accept()` and then `dismiss()` on the same dialog fails, because it's already closed.

**In this repo:** `acceptDialog(action)`, `dismissDialog(action)` and `answerPrompt(answer, action)`. Each returns the dialog's message so you can assert on it.

**Interview questions**

**Q36. Your test clicks Delete, a confirm box opens and the test hangs. Why?**
If a handler is registered but never calls `accept()` or `dismiss()`, the page waits for an answer forever. Without any handler, Playwright would dismiss it automatically.

**Q37. How do you check the text of an alert?**
Save `dialog.message()` inside the handler and assert on it after the action.

**Q38. Can Playwright handle a basic-auth login popup?**
That's not a JavaScript dialog. Pass the credentials to the context: `setHttpCredentials("user", "pass")`.

---

## 16. File uploads

```java
// An <input type="file">, even a hidden one
page.locator("input[type=file]").setInputFiles(Paths.get("src/test/resources/files/cv.pdf"));
page.locator("input[type=file]").setInputFiles(new Path[] {file1, file2}); // several
page.locator("input[type=file]").setInputFiles(new Path[0]);               // clear

// A button that opens the operating system's file chooser
FileChooser chooser = page.waitForFileChooser(() -> page.getByText("Upload").click());
chooser.setFiles(Paths.get("src/test/resources/files/cv.pdf"));
```

You can also upload content made in memory: `setInputFiles(new FilePayload("a.txt", "text/plain", bytes))`.

**In this repo:** `uploadFiles(input, files...)`, `uploadWithChooser(action, files...)`.

**Interview questions**

**Q39. How does Playwright deal with the operating system's file dialog?**
It never opens one. Playwright catches the file-chooser event and fills it in, so tests work headless and in CI.

---

## 17. File downloads

```java
Download download = page.waitForDownload(() -> page.getByText("Export CSV").click());
Path file = Paths.get("target/downloads", download.suggestedFilename());
download.saveAs(file);
String name = download.suggestedFilename();
String url = download.url();
```

Playwright stores downloads in a temporary folder that's deleted when the context closes, so call `saveAs` if you want to keep the file.

**In this repo:** `download(action)` saves the file under `target/downloads` and returns its path.

**Interview questions**

**Q40. How do you check a downloaded file's contents?**
Save it with `saveAs`, then read it with normal Java, for example `Files.readAllLines(path)`, or a CSV or PDF library.

---

## 18. Running JavaScript

```java
Object title = page.evaluate("document.title");
page.evaluate("document.getElementById('menu').click()");       // getElementById, not getByElementId
page.evaluate("key => localStorage.getItem(key)", "practice-login");
locator.evaluate("element => element.scrollTop = 0");
locator.dispatchEvent("click");
page.addInitScript("window.__TEST__ = true");                   // runs before page scripts, on every page
```

Pass values in as the second argument instead of joining strings into the script. Strings joined into scripts break on quotes and can run unintended code.

**In this repo:** `executeScript(script)`, `executeScript(locator, script)`, `localStorageItem(key)`.

**Interview questions**

**Q41. When would you use `evaluate`?**
To read things the page doesn't show, such as `localStorage` or a JavaScript variable, or to set up state. Avoid it for user actions, because it bypasses the checks that make tests realistic.

---

## 19. Screenshots, video and tracing

```java
page.screenshot(new Page.ScreenshotOptions()
        .setPath(Paths.get("target/screenshots/home.png"))
        .setFullPage(true));
locator.screenshot(new Locator.ScreenshotOptions().setPath(Paths.get("target/screenshots/form.png")));
byte[] png = page.screenshot();  // attach to a report

// Video: set on the context; the file is written when the context closes
browser.newContext(new Browser.NewContextOptions().setRecordVideoDir(Paths.get("target/videos")));

// Trace: actions, DOM snapshots, network and console, step by step
context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true).setSources(true));
// ... test ...
context.tracing().stop(new Tracing.StopOptions().setPath(Paths.get("target/traces/trace.zip")));
```

Open a trace at [trace.playwright.dev](https://trace.playwright.dev) or with:

```bash
mvn exec:java -e -D exec.mainClass=com.microsoft.playwright.CLI -D exec.args="show-trace target/traces/trace.zip"
```

**In this repo:** `screenshot(name)` and `screenshot(locator, name)` in `BasePage`. `Hooks` saves a trace and attaches a screenshot only when a scenario fails.

**Interview questions**

**Q42. What is the Trace Viewer, and why is it better than screenshots?**
It replays the test action by action, with a DOM snapshot before and after each action, plus the network calls, console messages and source line. You can inspect the page as it was at the moment of failure, not just look at a picture.

**Q43. Does Playwright for Java support visual comparison?**
Not built in. `toHaveScreenshot` exists only in the JavaScript test runner. In Java, compare screenshots with a library or a service such as Applitools or Percy.

---

## 20. Assertions

`PlaywrightAssertions` is part of the `playwright` dependency, so you don't add anything to `pom.xml`. Every assertion **retries** until it passes or the timeout ends (5 seconds by default).

```java
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

// Page
assertThat(page).hasTitle("Test Automation Practice | Hiraa Nachwani");
assertThat(page).hasURL(Pattern.compile(".*/dashboard"));

// State
assertThat(locator).isVisible();      assertThat(locator).isHidden();
assertThat(locator).isEnabled();      assertThat(locator).isDisabled();
assertThat(locator).isEditable();     assertThat(locator).isChecked();
assertThat(locator).isFocused();      assertThat(locator).isEmpty();
assertThat(locator).isAttached();     assertThat(locator).isInViewport();

// Content
assertThat(locator).hasText("Logged in as admin");             // whole text
assertThat(locator).containsText("admin");                     // part of the text
assertThat(locator).hasText(Pattern.compile("Role: \\w+"));
assertThat(list).hasText(new String[] {"One", "Two", "Three"}); // one per element, in order
assertThat(input).hasValue("admin");
assertThat(locator).hasAttribute("aria-pressed", "true");
assertThat(locator).hasClass(Pattern.compile("(^|\\s)active(\\s|$)"));
assertThat(locator).hasCSS("display", "none");
assertThat(rows).hasCount(3);

// Negation
assertThat(locator).not().isVisible();

// Per-assertion timeout
assertThat(locator).isVisible(new LocatorAssertions.IsVisibleOptions().setTimeout(10_000));

// API responses
assertThat(apiResponse).isOK();   // any status from 200 to 299
```

**In this repo:** the `assert...` helpers in `BasePage`. The step classes call `assertThat` directly, which works just as well.

**Interview questions**

**Q44. What is the difference between Playwright's `assertThat` and JUnit's `assertEquals`?**
Playwright's assertions wait and retry on locators and pages. `assertEquals(…, locator.innerText())` reads the text once and fails if the page hasn't updated yet. For anything on the page, use Playwright's assertions.

**Q45. What is the difference between `hasText` and `containsText`?**
`hasText` matches the whole text, ignoring extra whitespace. `containsText` matches part of it. Both accept a `Pattern`.

**Q46. Does Playwright for Java have soft assertions?**
No. The JavaScript runner has `expect.soft`, but Java doesn't. You can catch each `AssertionError`, collect them, and fail at the end of the test with all the messages.

**Q47. Why is `not().isVisible()` better than `!locator.isVisible()`?**
The assertion waits for the element to disappear. The `if` checks once, so it can pass while a closing animation is still running, or fail while the element is about to go.

---

## 21. Network: waiting, mocking and blocking

```java
// Wait for a request to finish
Response response = page.waitForResponse("**/api/users*", () -> page.getByText("Load").click());
int status = response.status();                 // check it with your own assertion

// Mock: answer from the test, without calling the server
page.route("**/api/users", route -> route.fulfill(new Route.FulfillOptions()
        .setStatus(200)
        .setContentType("application/json")
        .setBody("[{\"name\":\"Asha\"}]")));

// Simulate a server error
page.route("**/api/users", route -> route.fulfill(new Route.FulfillOptions().setStatus(500)));

// Block: images, ads, analytics or a failing service
page.route("**/*.{png,jpg}", Route::abort);

// Change a request and send it on
page.route("**/api/**", route -> route.resume(new Route.ResumeOptions()
        .setHeaders(Map.of("X-Test", "true"))));

// Listen to everything
page.onRequest(request -> System.out.println(request.method() + " " + request.url()));
page.onResponse(r -> { if (r.status() >= 400) System.out.println("Failed: " + r.url()); });
```

**In this repo:** `mockJson(urlGlob, status, json)`, `blockRequests(urlGlob)`, `waitForResponse(urlGlob, action)`.

**Interview questions**

**Q48. Why mock API responses in a UI test?**
To test states that are hard to create with real data: empty lists, errors, slow responses, unusual values. It also makes the test independent of other systems.

**Q49. What is the difference between `fulfill`, `abort` and `resume`?**
`fulfill` answers the request from the test. `abort` fails it as if the network were down. `resume` sends it on to the server, changed or unchanged.

---

## 22. Cookies, storage and saved login

```java
List<Cookie> cookies = context.cookies();
context.addCookies(List.of(new Cookie("session", "abc").setDomain("example.com").setPath("/")));
context.clearCookies();
page.evaluate("localStorage.clear()");

// Save cookies and localStorage after logging in once...
context.storageState(new BrowserContext.StorageStateOptions().setPath(Paths.get("target/auth/admin.json")));

// ...and start later contexts already logged in
browser.newContext(new Browser.NewContextOptions().setStorageStatePath(Paths.get("target/auth/admin.json")));
```

Storage state saves **cookies and `localStorage`, but not `sessionStorage`**. If an app keeps its login in `sessionStorage`, saving the state doesn't save the login. The practice site uses `sessionStorage` unless "Keep me logged in" is ticked, so the framework ticks it when it saves a login.

**In this repo:** `LoginStateCache` logs each user in once per run and saves `target/auth/<user>.json`. The step `Given I am logged in as the admin user` opens the browser with that file. See `dashboard.feature`. `BasePage` also has `cookies`, `clearCookies`, `localStorageItem` and `saveLoginState`.

**Interview questions**

**Q50. How do you avoid logging in through the UI in every test?**
Log in once, save the storage state to a file, and create each test's context with `setStorageStatePath`. Keep one or two tests that go through the real login form, so the login itself is still tested.

**Q51. Saved login state works for some apps but not others. Why?**
Either the app keeps the session in `sessionStorage`, which isn't saved, or the session expired or is tied to something else, such as the IP address. This framework makes new files on every run so it never reuses an expired login.

**Q52. How do you save login state safely with parallel tests?**
Make sure only one test creates each user's file. `LoginStateCache` uses `ConcurrentHashMap.computeIfAbsent`, so when several scenarios ask for the same user at once, one logs in and the others wait for its result.

---

## 23. API testing

`APIRequestContext` sends HTTP requests without a browser. Use it to test an API on its own, or in UI tests to create and clean up data much faster than through the screens.

The examples use [reqres.in](https://reqres.in), a free practice API with users, login and register endpoints.

### Creating the client

```java
APIRequestContext request = playwright.request().newContext(new APIRequest.NewContextOptions()
        .setBaseURL("https://reqres.in")                 // requests can then use "/api/users"
        .setExtraHTTPHeaders(Map.of(                     // sent with every request
                "x-api-key", "reqres-free-v1",
                "Accept", "application/json"))
        .setTimeout(15000));                             // the longest any request may take, in ms
// ...
request.dispose();                                       // free the responses kept in memory
```

There are three ways to get a request context, and they differ in cookies:

| Created with | Cookies |
|---|---|
| `playwright.request().newContext()` | Starts with none. Use it for API-only tests. |
| `context.request()` or `page.request()` | Shares the browser context's cookies, so it's logged in when the browser is, and its responses can set cookies in the browser. |

### Sending requests

```java
// GET, with query parameters encoded for you: /api/users?page=2&per_page=3
APIResponse list = request.get("/api/users", RequestOptions.create()
        .setQueryParam("page", 2)
        .setQueryParam("per_page", 3));

// POST with a Map or any Java object: Playwright turns it into JSON and sets Content-Type
APIResponse created = request.post("/api/users", RequestOptions.create()
        .setData(Map.of("name", "morpheus", "job", "leader")));
APIResponse fromObject = request.post("/api/users", RequestOptions.create()
        .setData(new NewUser("neo", "the one")));

// A String body is sent exactly as it is, so say what it is
APIResponse replaced = request.put("/api/users/2", RequestOptions.create()
        .setHeader("Content-Type", "application/json")
        .setData("{\"name\":\"morpheus\",\"job\":\"zion resident\"}"));

APIResponse changed = request.patch("/api/users/2", RequestOptions.create().setData(Map.of("job", "captain")));
APIResponse deleted = request.delete("/api/users/2");

// Any method, for the rare ones (HEAD, OPTIONS)
APIResponse head = request.fetch("/api/users", RequestOptions.create().setMethod("HEAD"));

// Other request options
RequestOptions.create()
        .setHeader("Authorization", "Bearer " + token)  // one request only
        .setForm(FormData.create().set("name", "neo"))   // a URL-encoded form
        .setMultipart(FormData.create().set("file", Paths.get("cv.pdf"))) // a file upload
        .setTimeout(1000)                                // overrides the context's timeout
        .setFailOnStatusCode(true)                       // throw on 4xx and 5xx
        .setMaxRedirects(0);                             // don't follow redirects
```

### Reading the response

```java
int status = response.status();                     // 200
String statusText = response.statusText();          // "OK"
boolean ok = response.ok();                         // true for 200 to 299
String url = response.url();                        // the full URL that was called
String type = response.headers().get("content-type"); // header names are lower case
String body = response.text();                      // the body as text
byte[] bytes = response.body();                     // the body as bytes, for files

assertThat(response).isOK();                        // Playwright's only API assertion
assertThat(response).not().isOK();
```

An error status such as 404 or 500 does **not** throw. The response comes back normally, and the test must check it. Pass `setFailOnStatusCode(true)` when any error should stop the test, for example in a setup call.

### Reading JSON

Playwright reads the body as text. Parse it with Gson, which Playwright already uses, or with Jackson. There are two styles:

```java
// 1. A tree: quick for checking a few fields
JsonObject json = JsonParser.parseString(response.text()).getAsJsonObject();
int page = json.get("page").getAsInt();
JsonArray users = json.getAsJsonArray("data");
String firstEmail = users.get(0).getAsJsonObject().get("email").getAsString();

// 2. A class: the JSON fields are copied into fields with the same names
class UserResponse { User data; }
class User { int id; String email; String first_name; String last_name; }

UserResponse user = new Gson().fromJson(response.text(), UserResponse.class);
assert user.data.first_name.equals("Janet");
```

Turning JSON into a Java object is called **deserialisation**. Turning an object into JSON, as `setData(new NewUser(...))` does, is **serialisation**.

### Status codes testers should know

| Code | Name | Means |
|---|---|---|
| 200 | OK | It worked, and here's the result |
| 201 | Created | A POST created something; the body usually has its id |
| 204 | No Content | It worked, and there's no body. Usual for DELETE |
| 400 | Bad Request | The request is wrong, such as a missing field. reqres: `{"error":"Missing password"}` |
| 401 | Unauthorized | No credentials, or they weren't accepted |
| 403 | Forbidden | The credentials are fine, but not allowed to do this |
| 404 | Not Found | Nothing at that path |
| 409 | Conflict | Clashes with existing data, such as a duplicate |
| 429 | Too Many Requests | Rate limit. The `Retry-After` header says when to try again |
| 500 | Internal Server Error | The server failed: always a bug worth reporting |
| 503 | Service Unavailable | The server is down or overloaded |

### Login tokens

Most APIs give you a token when you log in, which you then send with every request:

```java
APIResponse login = request.post("/api/login", RequestOptions.create()
        .setData(Map.of("email", "eve.holt@reqres.in", "password", "cityslicka")));
String token = JsonParser.parseString(login.text()).getAsJsonObject().get("token").getAsString();

ApiClient api = new ApiClient(request).withBearerToken(token);  // "Authorization: Bearer <token>"
APIResponse me = api.get("/api/users/2");
```

reqres is a practice API, and its login token isn't accepted anywhere: its `/api` endpoints answer **401** to a Bearer token and take the `x-api-key` header instead. `APITest` uses that as a negative test of authorisation.

### Response time and timeouts

```java
long start = System.nanoTime();
APIResponse slow = request.get("/api/users", RequestOptions.create().setQueryParam("delay", 2));
long millis = (System.nanoTime() - start) / 1_000_000;          // about 2000

try {
    request.get("/api/users", RequestOptions.create().setQueryParam("delay", 3).setTimeout(1000));
} catch (PlaywrightException e) {
    // TimeoutError, a subclass of PlaywrightException, after 1 second
}
```

A response-time check in a functional test should allow plenty of margin: it catches something that has become badly slow, not small changes. Load testing needs a dedicated tool such as JMeter, Gatling or k6.

### Rate limits

Shared public APIs limit how much you can call them. reqres allows 20 requests a minute, and 40 a day from one IP address with the shared demo key; it answers **429** after that. When a test gets a 429, report it as a rate limit, not as a failed check, and don't retry in a tight loop: wait for the time in `Retry-After`. For regular runs, use your own key or mock the API.

**In this repo:**
- `src/test/java/org/thementorleague/bdd/backbase/APITest.java` runs every operation above against reqres, with 51 checks. Run it from the IDE, or with `./mvnw -q test-compile exec:java -Dexec.mainClass=org.thementorleague.bdd.backbase.APITest -Dexec.classpathScope=test`. With the shared key, that's two runs a day; set your own key in `TEST_REQRES_APIKEY` for more.
- `ApiClient` wraps `get`, `post`, `put`, `patch`, `delete` and `postForm`, with `withHeader` and `withBearerToken`.
- `BrowserSession.api()` creates the request context for a Cucumber scenario. `api.feature` checks that the practice site's pages respond and that an unknown page returns 404, without launching a browser.

**Interview questions**

**Q53. Why use Playwright for API tests instead of REST Assured?**
One tool for both, with shared login: you can create data through the API and check it in the UI in the same test, or log in in the browser and call the API with the same cookies through `context.request()`. REST Assured has a richer syntax for checking JSON, so teams with large API suites often use both.

**Q54. Does a 404 response throw an exception?**
No, not by default. Check `status()` or `assertThat(response).isOK()`. Pass `setFailOnStatusCode(true)` to make error statuses throw.

**Q55. How do you parse a JSON response?**
Read `response.text()` and parse it with Gson or Jackson, either into a tree (`JsonObject`) to check a few fields, or into a Java class when you use many fields or the same response in several tests.

**Q56. What is the difference between PUT and PATCH?**
PUT replaces the whole resource with what you send, so fields you leave out may be cleared. PATCH changes only the fields you send. In `APITest`, the PATCH response contains only `job`, because only `job` was sent.

**Q57. What is the difference between 401 and 403?**
401 means the server doesn't know who you are: no credentials, or ones it doesn't accept. 403 means it knows who you are, but you aren't allowed to do this. Test both: no token, a wrong or expired token, and a valid token for a user without the right role.

**Q58. Which HTTP methods are idempotent, and why does it matter?**
GET, PUT and DELETE are: sending the same request twice leaves the same result as sending it once. POST isn't: two POSTs usually create two records. It matters for retries. Retrying a failed POST can create duplicates, so a test that retries must use idempotent calls or clean up after itself.

**Q59. What would you check in an API response besides the status?**
The body's values, its structure (required fields present, right types), headers such as `Content-Type`, error messages for invalid input, and that the change really happened, by reading it back with a GET or from the database (section 24).

**Q60. How do you check that a response has the right structure?**
Playwright has no schema check. Map the response onto a Java class, which fails when the structure doesn't fit, or validate against a JSON Schema with a library such as `networknt/json-schema-validator`.

**Q61. Your API tests fail with 429 in CI. What do you do?**
It's a rate limit, not a bug in the product. Use a key with a higher limit for CI, run fewer API tests against the shared service, mock it for most tests, or wait for the `Retry-After` time before retrying. Make the test report a 429 clearly, as `APITest` does, so nobody wastes time looking for a bug.

**Q62. Should UI tests create their data through the UI or the API?**
Through the API, or directly in the database, when the screens that create the data aren't what the test is about. It's faster and less fragile. Keep separate tests for the screens that create data.

---

## 24. Database verification

Some results can't be seen on screen or in an API response: a row written to an audit table, a status changed by a background job, a record that was deleted. For those, the test reads the database with **JDBC**, Java's standard database API. JDBC code is the same for every database; only the connection URL and the driver dependency change.

The examples use H2, a database that runs inside the test, filled from `src/test/resources/db/practice-db.sql`. Its tables are `users` (the practice site's login users), `courses` and `enrollments`.

### Connecting

```java
// URL formats:
//   H2 in memory  jdbc:h2:mem:practice
//   MySQL         jdbc:mysql://localhost:3306/practice
//   PostgreSQL    jdbc:postgresql://localhost:5432/practice
//   Oracle        jdbc:oracle:thin:@localhost:1521/XEPDB1
//   SQL Server    jdbc:sqlserver://localhost:1433;databaseName=practice
try (Connection connection = DriverManager.getConnection(url, user, password)) {
    connection.isValid(2);   // true if the database answers within 2 seconds
    // ... queries ...
}                            // try-with-resources closes the connection, even after a failure
```

Since JDBC 4, the driver registers itself when its jar is on the classpath, so `Class.forName("com.mysql.cj.jdbc.Driver")` is no longer needed. Keep the URL, user and password in config, and the password in an environment variable, never in the code.

### The three kinds of execute

| Method | For | Returns |
|---|---|---|
| `executeQuery(sql)` | `SELECT` | A `ResultSet` of rows |
| `executeUpdate(sql)` | `INSERT`, `UPDATE`, `DELETE` | The number of rows changed |
| `execute(sql)` | Anything, such as `CREATE TABLE` | `true` if it produced a `ResultSet` |

### Statement and PreparedStatement

```java
// PreparedStatement: the value travels separately from the SQL
try (PreparedStatement statement = connection.prepareStatement(
        "SELECT id, full_name, role, locked, email FROM users WHERE username = ?")) {
    statement.setString(1, "admin");                 // the first ?, counted from 1
    try (ResultSet resultSet = statement.executeQuery()) {
        if (resultSet.next()) {                      // move to the first row; false if none
            int id = resultSet.getInt("id");
            String role = resultSet.getString("role");
            boolean locked = resultSet.getBoolean("locked");
        }
    }
}

// Never build SQL from values by joining strings:
// "SELECT * FROM users WHERE username = '" + name + "'"
// A name such as  ' OR '1'='1  returns every user. That is SQL injection.
```

Use a plain `Statement` only for fixed SQL you wrote yourself, with no values from outside.

### Reading results

A `ResultSet` is a cursor that starts **before** the first row. Each `next()` moves to the next row and returns `false` when there are no more. A query that finds nothing gives an empty `ResultSet`: no exception and no `null`.

```java
List<String> learners = new ArrayList<>();
while (resultSet.next()) {
    learners.add(resultSet.getString("username"));
}
```

Rules that catch people out:

- **Columns are counted from 1**, in both `getInt(1)` and `setString(1, ...)`.
- **Use `ORDER BY` whenever order matters.** Without it, the database may return rows in any order, and a check on a list becomes flaky.
- **`NULL` reads as `0` or `false`** from `getInt` and `getBoolean`. Call `resultSet.wasNull()` straight after to tell a real 0 from a `NULL`. `getString` returns `null`.
- **In SQL, `= NULL` never matches.** Write `IS NULL`. In the sample data, `WHERE email = NULL` finds 0 users and `WHERE email IS NULL` finds 1.
- **Money is a `BigDecimal`.** Compare it with `compareTo`, because `equals` also compares the number of decimals: `new BigDecimal("119.97").equals(new BigDecimal("119.970"))` is `false`.
- **Read dates as `LocalDate`**, with `resultSet.getObject("enrolled_on", LocalDate.class)`, not as strings.
- **Column-name case differs between databases.** H2 and Oracle report `USERNAME`, PostgreSQL reports `username`. Compare names in lower case.

### Changing data and verifying it

```java
try (PreparedStatement insert = connection.prepareStatement(
        "INSERT INTO users (id, username, full_name, role, locked, email) VALUES (?, ?, ?, ?, ?, ?)")) {
    insert.setInt(1, 5);
    insert.setString(2, "newbie");
    insert.setString(3, "New Learner");
    insert.setString(4, "Learner");
    insert.setBoolean(5, false);
    insert.setNull(6, Types.VARCHAR);            // write NULL explicitly
    int rows = insert.executeUpdate();           // 1
}
// Then read the row back and check each column

// Batch: many rows in one round trip
try (PreparedStatement batch = connection.prepareStatement(
        "INSERT INTO courses (id, title, price) VALUES (?, ?, ?)")) {
    batch.setInt(1, 4);
    batch.setString(2, "Selenium Basics");
    batch.setBigDecimal(3, new BigDecimal("19.99"));
    batch.addBatch();                            // queue this row
    batch.setInt(1, 5);
    batch.setString(2, "CI with GitHub Actions");
    batch.setBigDecimal(3, new BigDecimal("24.99"));
    batch.addBatch();
    int[] counts = batch.executeBatch();         // send both: one count per row
}
```

An `UPDATE` or `DELETE` that matches nothing isn't an error: it returns 0. Check the count, or a test can pass without changing anything.

### Transactions

```java
connection.setAutoCommit(false);        // collect changes instead of saving each one
try {
    // ... several updates ...
    connection.commit();                // save them all
} catch (SQLException e) {
    connection.rollback();              // or undo them all
    throw e;
} finally {
    connection.setAutoCommit(true);     // restore it, or later statements are never saved
}
```

A test that changes shared data can run inside a transaction and roll back at the end, leaving the data as it found it. That only works when the test and the application use the same connection. For changes the application makes through its own connection, delete what the test created instead.

### Errors

A `SQLException` carries a **SQLState**, a standard five-character code. Class `23` means a constraint was broken, and `23505` is a duplicate unique key on most databases. Check the SQLState rather than the message, which differs between databases and languages.

### A reusable wrapper

```java
try (DatabaseClient db = DatabaseClient.fromConfig()) {
    Number count = (Number) db.queryForValue("SELECT COUNT(*) FROM enrollments WHERE progress = ?", 100);
    Map<String, Object> student = db.queryForRow("SELECT username, role FROM users WHERE id = ?", 2);
    List<Map<String, Object>> cheap = db.queryForList("SELECT title FROM courses WHERE price < ?", new BigDecimal("30"));
    int deleted = db.update("DELETE FROM courses WHERE id = ?", 6);
}
```

`COUNT(*)` comes back as a `Long` on most databases, so compare it through `Number`.

### SQL questions testers get asked

Each query below runs against the sample data, and the answer shown is what it returns.

| Question | Query | Answer |
|---|---|---|
| Second-highest price | `SELECT MAX(price) FROM courses WHERE price < (SELECT MAX(price) FROM courses)` | 39.99 |
| The same, with paging | `SELECT price FROM courses ORDER BY price DESC OFFSET 1 ROW FETCH NEXT 1 ROW ONLY` (MySQL and PostgreSQL also accept `LIMIT 1 OFFSET 1`) | 39.99 |
| Values that appear more than once | `SELECT role, COUNT(*) FROM users GROUP BY role HAVING COUNT(*) > 1` | Learner, 3 |
| Users with no enrollments | `SELECT u.username FROM users u LEFT JOIN enrollments e ON e.user_id = u.id WHERE e.user_id IS NULL` | locked |
| The same, another way | `SELECT username FROM users u WHERE NOT EXISTS (SELECT 1 FROM enrollments e WHERE e.user_id = u.id)` | locked |
| Average progress per course | `SELECT c.title, AVG(e.progress) FROM courses c JOIN enrollments e ON e.course_id = c.id GROUP BY c.title` | API Testing 0, Cucumber BDD 40, Playwright with Java 90 |
| `INNER JOIN` against `LEFT JOIN` | `COUNT(*)` of `users JOIN enrollments`, then of `users LEFT JOIN enrollments` | 4, then 5: the left join keeps the locked user, with no enrollment |
| `COUNT(*)` against `COUNT(column)` | `SELECT COUNT(*), COUNT(email) FROM users` | 4 and 3: `COUNT(column)` skips `NULL` |

**In this repo:**
- `src/test/java/org/thementorleague/bdd/backbase/DBTest.java` runs every operation above, with 54 checks. Run it from the IDE, or with `./mvnw -q test-compile exec:java -Dexec.mainClass=org.thementorleague.bdd.backbase.DBTest -Dexec.classpathScope=test`.
- `DatabaseClient` in `src/main/java/org/thementorleague/db/` is the wrapper.
- `db.url`, `db.user` and `db.password` are in `practice.properties`. To use a real database, change the URL, add its JDBC driver to `pom.xml`, and set `TEST_DB_PASSWORD`.

**Interview questions**

**Q63. What is the difference between Statement and PreparedStatement?**
A `PreparedStatement` sends the SQL with `?` placeholders and the values separately, so values can't change the meaning of the query. That prevents SQL injection and handles quotes in data, such as O'Brien. The database can also reuse its plan for the query. Use `Statement` only for fixed SQL with no outside values.

**Q64. What is SQL injection, and how would you test for it?**
It's when input is joined into SQL and changes the query, such as entering `' OR '1'='1` as a username to log in without a password. Test inputs with quotes, comments (`--`) and `OR` conditions in every field that reaches the database, and check that they're treated as plain text. The fix in code is always parameters.

**Q65. When should a test check the database rather than the UI or API?**
When the result isn't visible any other way: audit records, background jobs, data the API doesn't return, or a delete that should really remove the row. Otherwise prefer the UI or API, because database checks are tied to the schema and break when it changes even though the product still works.

**Q66. The application writes to the database in the background, and your check runs before the row exists. What do you do?**
Poll: run the query repeatedly with a short pause until the row appears or a time limit passes, then fail with a clear message. Never use a fixed sleep, for the same reason as in UI tests (section 3).

**Q67. How do you keep database tests independent when they run in parallel?**
Give each test its own data, for example usernames with a random suffix, so tests never read or change each other's rows. Delete what each test created afterwards, or roll back if the test owns the transaction. Never rely on rows another test made.

**Q68. Why close connections, statements and result sets?**
Each holds resources on the database server. A test suite that leaks connections eventually exhausts the server's limit, and later tests fail with errors that have nothing to do with them. try-with-resources closes them even when a check fails. For many tests, a connection pool such as HikariCP reuses connections instead of opening new ones.

**Q69. What is the difference between DELETE, TRUNCATE and DROP?**
`DELETE` removes chosen rows, can use `WHERE`, and can be rolled back. `TRUNCATE` removes every row at once, faster, usually without per-row triggers, and on many databases it can't be rolled back. `DROP` removes the whole table, structure and all.

**Q70. What is the difference between WHERE and HAVING?**
`WHERE` filters rows before grouping. `HAVING` filters groups after `GROUP BY`, so it can use totals such as `COUNT(*) > 1`.

**Q71. Is an in-memory database like H2 good enough for testing?**
For learning, and for fast checks of your own data-access code, yes. For anything that depends on one database's behaviour (its SQL dialect, types, locking or functions), test against the same database as production. Testcontainers can start a real PostgreSQL or MySQL in Docker for each test run.

**Q72. How would you test a sign-up from end to end?**
Fill in the form in the UI and check the confirmation, call the API to check the new user is returned, and query the database to check the row, including fields the UI never shows, such as the password stored as a hash rather than plain text. Then delete the user so the test can run again.

---

## 25. Debugging tools

| Tool | How to use it | What it's for |
|---|---|---|
| Headed and slow mode | `-Dheadless=false -DslowMo=500` in this repo | Watch the test run |
| Inspector | `page.pause()`, or set `PWDEBUG=1` | Stop, step through and try locators live |
| Codegen | `mvn exec:java -e -D exec.mainClass=com.microsoft.playwright.CLI -D exec.args="codegen https://hiraanachwani.com/practice/"` | Record clicks into code and find good locators |
| Trace Viewer | `show-trace` (section 19) | See exactly what happened in a failed run |
| Console messages | `page.onConsoleMessage(m -> System.out.println(m.text()))` | See the page's own errors |
| Highlight | `locator.highlight()` | Show which element a locator matches |

**Interview questions**

**Q73. A test fails only in CI. How do you investigate?**
Open the trace saved for the failure. It shows the DOM, network and console at each step. Then compare what's different in CI: viewport size, headless mode, speed, time zone, locale and test data.

---

## 26. Mixed interview questions

**Q74. What makes Playwright tests less flaky than Selenium tests?**
Auto-waiting before actions, assertions that retry, locators that never go stale, a fresh context per test, and network control for unreliable services.

**Q75. Name the browsers Playwright supports.**
Chromium (and so Chrome and Edge), Firefox and WebKit, which is the engine of Safari. All three run on Windows, macOS and Linux.

**Q76. Does Playwright support parallel tests in Java?**
Playwright doesn't run tests itself in Java. The test runner does: JUnit, TestNG or Cucumber. Each thread needs its own `Playwright` instance.

**Q77. How do you install the browsers on a CI machine?**
They download on the first `Playwright.create()`. To do it in advance, run the CLI with `install --with-deps`, which also installs the Linux libraries the browsers need. You can also use the official `mcr.microsoft.com/playwright/java` Docker image.

**Q78. What would you put in a BasePage, and what would you leave out?**
Put in helpers every page needs: locator shortcuts, waits, dialogs, files, frames and screenshots. Leave out anything specific to one page, and avoid wrapping every Playwright call one-to-one when the wrapper adds nothing, because it hides useful options. In this repo, the helpers that add value are the ones that bundle several steps or fix a common mistake: `acceptDialog`, `download`, `openNewTab`, `withKeyHeld`.

**Q79. Should page objects contain assertions?**
Opinions differ. Keeping them in the steps or tests makes the page objects reusable for any check. A common middle ground, used here, is to have page objects return locators and keep assertions in the steps, while `BasePage` offers assertion helpers for convenience.

**Q80. Would you use `setForce(true)` to fix a flaky click?**
Not as a first step. It hides real problems, such as an overlay a real user would also see. Find out what blocks the element and wait for that instead.

---

## 27. Practice tasks

Use the pages under [hiraanachwani.com/practice](https://hiraanachwani.com/practice/).

1. Log in with "Keep me logged in" unticked, open a second tab in the same context, and assert that the second tab is logged out. Repeat with it ticked and assert the opposite.
2. Write a scenario that starts logged in as the student user and logs out, using `Given I am logged in as the student user`.
3. Add a `mockJson` call that makes a page's request return an error, and assert what the page shows.
4. Replace the loop in `Interview.java`'s AJAX section with a single `filter(...).click()`.
5. Make a soft-assertion helper that collects failures and reports all of them at the end of a scenario.
6. Add video recording that's kept only for failed scenarios, next to the trace in `Hooks`.
7. Write an API scenario that checks a page's `Content-Type` header is `text/html`.
8. In `APITest`, map the response of `GET /api/users?page=2` onto a Java class, and check that every user on the page has an id between 7 and 12.
9. Add a negative API test: `POST /api/register` with an email that isn't one of reqres's users, and check the status and error message.
10. In `DBTest`, write a query for the course with the most enrollments, and check it's "Playwright with Java".
11. Add a polling helper to `DatabaseClient` that runs a query until it returns a row or a time limit passes (question 66).
12. Write a test that inserts a user with a random username, checks it, and deletes it, so it can run in parallel with itself.
