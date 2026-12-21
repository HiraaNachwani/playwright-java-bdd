package org.thementorleague.pages;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Dialog;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.FileChooser;
import com.microsoft.playwright.FrameLocator;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Mouse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.Cookie;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.MouseButton;
import com.microsoft.playwright.options.SelectOption;
import com.microsoft.playwright.options.WaitForSelectorState;
import org.thementorleague.config.ConfigReader;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Behaviour shared by every page object.
 *
 * Page objects keep their locators as fields and call these helpers. Playwright waits for an
 * element to be visible, enabled and stable before acting on it, so no explicit waits are needed
 * before clicks or fills. Use the wait helpers only for things Playwright cannot know about.
 */
public abstract class BasePage {

    private static final Path DOWNLOAD_DIR = Paths.get("target", "downloads");
    private static final Path SCREENSHOT_DIR = Paths.get("target", "screenshots");

    protected final Page page;

    protected BasePage(Page page) {
        this.page = page;
    }

    // ------------------------------------------------------------------ Navigation

    /** Opens a path on the site, for example "/practice/". */
    protected void navigateTo(String path) {
        page.navigate(ConfigReader.get("baseUrl") + path);
    }

    /** Waits until the URL ends with the path and the page has fully loaded. */
    protected void waitForPath(String path) {
        page.waitForURL("**" + path);
    }

    protected void reload() {
        page.reload();
    }

    protected void goBack() {
        page.goBack();
    }

    protected void goForward() {
        page.goForward();
    }

    /** For pages that keep loading data after the load event, such as dashboards that poll. */
    protected void waitForNetworkIdle() {
        page.waitForLoadState(LoadState.NETWORKIDLE);
    }

    public String title() {
        return page.title();
    }

    public String currentUrl() {
        return page.url();
    }

    // ------------------------------------------------------------------ Locators

    protected Locator testId(String id) {
        return page.getByTestId(id);
    }

    protected Locator button(String name) {
        return byRole(AriaRole.BUTTON, name);
    }

    protected Locator link(String name) {
        return byRole(AriaRole.LINK, name);
    }

    protected Locator byRole(AriaRole role, String name) {
        return page.getByRole(role, new Page.GetByRoleOptions().setName(name));
    }

    protected Locator byLabel(String label) {
        return page.getByLabel(label);
    }

    protected Locator byText(String text) {
        return page.getByText(text);
    }

    protected Locator byPlaceholder(String placeholder) {
        return page.getByPlaceholder(placeholder);
    }

    /**
     * CSS or XPath. CSS also finds elements inside open shadow roots without any extra steps;
     * XPath does not enter shadow roots, so use CSS or a getBy... locator for shadow DOM.
     */
    protected Locator css(String selector) {
        return page.locator(selector);
    }

    /** The item in a list or dropdown whose text contains the given text. */
    protected Locator itemWithText(Locator items, String text) {
        return items.filter(new Locator.FilterOptions().setHasText(text));
    }

    // ------------------------------------------------------------------ Click and mouse

    protected void click(Locator locator) {
        locator.click();
    }

    protected void doubleClick(Locator locator) {
        locator.dblclick();
    }

    protected void rightClick(Locator locator) {
        locator.click(new Locator.ClickOptions().setButton(MouseButton.RIGHT));
    }

    /** Skips the checks that the element is visible and not covered. Use only when an overlay blocks a real user too. */
    protected void forceClick(Locator locator) {
        locator.click(new Locator.ClickOptions().setForce(true));
    }

    /** Clicks with JavaScript. Last resort: a real user could not click an element this needs. */
    protected void jsClick(Locator locator) {
        locator.evaluate("element => element.click()");
    }

    protected void hover(Locator locator) {
        locator.hover();
    }

    protected void dragAndDrop(Locator source, Locator target) {
        source.dragTo(target);
    }

    /** For drag targets that dragTo cannot handle, such as sliders and canvas drawing. */
    protected void dragByOffset(Locator source, double offsetX, double offsetY) {
        BoundingBox box = source.boundingBox();
        double startX = box.x + box.width / 2;
        double startY = box.y + box.height / 2;
        page.mouse().move(startX, startY);
        page.mouse().down();
        page.mouse().move(startX + offsetX, startY + offsetY, new Mouse.MoveOptions().setSteps(10));
        page.mouse().up();
    }

    protected void scrollIntoView(Locator locator) {
        locator.scrollIntoViewIfNeeded();
    }

    protected void scrollBy(double deltaX, double deltaY) {
        page.mouse().wheel(deltaX, deltaY);
    }

    // ------------------------------------------------------------------ Text input and keyboard

    /** Clears the field, then sets its value in one step. */
    protected void fill(Locator locator, String text) {
        locator.fill(text);
    }

    protected void clear(Locator locator) {
        locator.clear();
    }

    /** Types one key at a time, for fields that react to each key, such as search suggestions. */
    protected void typeSlowly(Locator locator, String text) {
        locator.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(100));
    }

    /** A key or combination on a field, for example "Enter", "Tab" or "Control+A". */
    protected void press(Locator locator, String key) {
        locator.press(key);
    }

    /** A key or combination on whichever element has focus. */
    protected void pressKey(String key) {
        page.keyboard().press(key);
    }

    /** Keeps a key held down while the action runs, for example Shift while clicking items. */
    protected void withKeyHeld(String key, Runnable action) {
        page.keyboard().down(key);
        try {
            action.run();
        } finally {
            page.keyboard().up(key);
        }
    }

    // ------------------------------------------------------------------ Checkboxes, radios, dropdowns

    protected void check(Locator locator) {
        locator.check();
    }

    protected void uncheck(Locator locator) {
        locator.uncheck();
    }

    protected void setChecked(Locator locator, boolean checked) {
        locator.setChecked(checked);
    }

    /** For a native select element. Matches the option's value or its visible text. */
    protected void selectByValueOrText(Locator select, String valueOrText) {
        select.selectOption(valueOrText);
    }

    protected void selectByLabel(Locator select, String label) {
        select.selectOption(new SelectOption().setLabel(label));
    }

    protected void selectByIndex(Locator select, int index) {
        select.selectOption(new SelectOption().setIndex(index));
    }

    protected void selectMany(Locator select, String... valuesOrTexts) {
        select.selectOption(valuesOrTexts);
    }

    /** For custom dropdowns built from divs or lists: opens it, then clicks the matching item. */
    protected void selectFromCustomDropdown(Locator dropdown, Locator options, String text) {
        dropdown.click();
        itemWithText(options, text).first().click();
    }

    // ------------------------------------------------------------------ Reading values

    public String text(Locator locator) {
        return locator.innerText();
    }

    public List<String> allTexts(Locator locator) {
        return locator.allInnerTexts();
    }

    public String value(Locator locator) {
        return locator.inputValue();
    }

    public String attribute(Locator locator, String name) {
        return locator.getAttribute(name);
    }

    /** Counts matches now, without waiting. Assert with hasCount when the number should settle first. */
    public int count(Locator locator) {
        return locator.count();
    }

    /** Checks once, without waiting. Use for branching, never for assertions. */
    public boolean isVisibleNow(Locator locator) {
        return locator.isVisible();
    }

    // ------------------------------------------------------------------ Waits

    protected void waitForVisible(Locator locator, double timeoutMs) {
        waitForState(locator, WaitForSelectorState.VISIBLE, timeoutMs);
    }

    /** For spinners and overlays that must go away before the next step. */
    protected void waitForHidden(Locator locator, double timeoutMs) {
        waitForState(locator, WaitForSelectorState.HIDDEN, timeoutMs);
    }

    protected void waitForState(Locator locator, WaitForSelectorState state, double timeoutMs) {
        locator.waitFor(new Locator.WaitForOptions().setState(state).setTimeout(timeoutMs));
    }

    /** Runs the action and waits for the response from a URL that matches the glob, for example "**&#47;api/users*". */
    protected Response waitForResponse(String urlGlob, Runnable action) {
        return page.waitForResponse(urlGlob, action);
    }

    // ------------------------------------------------------------------ Frames

    protected FrameLocator frame(String frameSelector) {
        return page.frameLocator(frameSelector);
    }

    /** A frame inside a frame, for example nestedFrame("#outer", "#inner"). */
    protected FrameLocator nestedFrame(String... frameSelectors) {
        FrameLocator frame = page.frameLocator(frameSelectors[0]);
        for (int i = 1; i < frameSelectors.length; i++) {
            frame = frame.frameLocator(frameSelectors[i]);
        }
        return frame;
    }

    // ------------------------------------------------------------------ Tabs and windows

    /** Runs the action that opens a new tab or popup and returns that page, loaded. */
    protected Page openNewTab(Runnable action) {
        Page newPage = page.context().waitForPage(action);
        newPage.waitForLoadState();
        return newPage;
    }

    protected void switchTo(Page other) {
        other.bringToFront();
    }

    protected List<Page> openTabs() {
        return page.context().pages();
    }

    // ------------------------------------------------------------------ Alerts and dialogs

    /** Accepts the next alert, confirm or prompt that the action opens, and returns its message. */
    protected String acceptDialog(Runnable action) {
        return handleDialog(action, Dialog::accept);
    }

    protected String dismissDialog(Runnable action) {
        return handleDialog(action, Dialog::dismiss);
    }

    /** Types the answer into the next prompt and accepts it. */
    protected String answerPrompt(String answer, Runnable action) {
        return handleDialog(action, dialog -> dialog.accept(answer));
    }

    // The handler must be registered before the action, or Playwright dismisses the dialog itself
    private String handleDialog(Runnable action, Consumer<Dialog> response) {
        String[] message = new String[1];
        page.onceDialog(dialog -> {
            message[0] = dialog.message();
            response.accept(dialog);
        });
        action.run();
        return message[0];
    }

    // ------------------------------------------------------------------ Uploads and downloads

    /** For an input of type file, even a hidden one. */
    protected void uploadFiles(Locator fileInput, Path... files) {
        fileInput.setInputFiles(files);
    }

    /** For upload buttons that open the file chooser without a file input you can reach. */
    protected void uploadWithChooser(Runnable openChooser, Path... files) {
        FileChooser chooser = page.waitForFileChooser(openChooser);
        chooser.setFiles(files);
    }

    /** Runs the action that starts a download and saves the file under target/downloads. */
    protected Path download(Runnable action) {
        Download download = page.waitForDownload(action);
        Path target = DOWNLOAD_DIR.resolve(download.suggestedFilename());
        download.saveAs(target);
        return target;
    }

    // ------------------------------------------------------------------ JavaScript

    protected Object executeScript(String script) {
        return page.evaluate(script);
    }

    protected Object executeScript(Locator locator, String script) {
        return locator.evaluate(script);
    }

    // ------------------------------------------------------------------ Screenshots

    public Path screenshot(String name) {
        Path file = SCREENSHOT_DIR.resolve(name + ".png");
        page.screenshot(new Page.ScreenshotOptions().setPath(file).setFullPage(true));
        return file;
    }

    public Path screenshot(Locator locator, String name) {
        Path file = SCREENSHOT_DIR.resolve(name + ".png");
        locator.screenshot(new Locator.ScreenshotOptions().setPath(file));
        return file;
    }

    // ------------------------------------------------------------------ Network mocking

    /** Answers every request to a matching URL with this JSON, without calling the server. */
    protected void mockJson(String urlGlob, int status, String json) {
        page.route(urlGlob, route -> route.fulfill(new Route.FulfillOptions()
                .setStatus(status)
                .setContentType("application/json")
                .setBody(json)));
    }

    /** Fails requests to matching URLs, for testing how the page handles a server that is down. */
    protected void blockRequests(String urlGlob) {
        page.route(urlGlob, Route::abort);
    }

    // ------------------------------------------------------------------ Cookies and storage

    protected List<Cookie> cookies() {
        return page.context().cookies();
    }

    protected void clearCookies() {
        page.context().clearCookies();
    }

    protected String localStorageItem(String key) {
        return (String) page.evaluate("key => window.localStorage.getItem(key)", key);
    }

    /** Saves cookies and local storage, so a later context can start already logged in. */
    protected void saveLoginState(Path file) {
        page.context().storageState(new BrowserContext.StorageStateOptions().setPath(file));
    }

    // ------------------------------------------------------------------ Assertions
    // Playwright assertions retry until they pass or the timeout ends (5 seconds unless changed
    // with PlaywrightAssertions.setDefaultAssertionTimeout), so they are safe for dynamic pages.

    public void assertTitle(String expected) {
        assertThat(page).hasTitle(expected);
    }

    public void assertUrlContains(String part) {
        assertThat(page).hasURL(Pattern.compile(".*" + Pattern.quote(part) + ".*"));
    }

    public void assertVisible(Locator locator) {
        assertThat(locator).isVisible();
    }

    public void assertHidden(Locator locator) {
        assertThat(locator).isHidden();
    }

    public void assertEnabled(Locator locator) {
        assertThat(locator).isEnabled();
    }

    public void assertDisabled(Locator locator) {
        assertThat(locator).isDisabled();
    }

    public void assertEditable(Locator locator) {
        assertThat(locator).isEditable();
    }

    public void assertChecked(Locator locator) {
        assertThat(locator).isChecked();
    }

    public void assertNotChecked(Locator locator) {
        assertThat(locator).not().isChecked();
    }

    public void assertFocused(Locator locator) {
        assertThat(locator).isFocused();
    }

    public void assertEmpty(Locator locator) {
        assertThat(locator).isEmpty();
    }

    /** The element's whole text equals the expected text, ignoring extra whitespace. */
    public void assertText(Locator locator, String expected) {
        assertThat(locator).hasText(expected);
    }

    /** One element per expected text, in this order. For lists and table columns. */
    public void assertTexts(Locator locator, String... expected) {
        assertThat(locator).hasText(expected);
    }

    public void assertContainsText(Locator locator, String expected) {
        assertThat(locator).containsText(expected);
    }

    public void assertTextMatches(Locator locator, Pattern pattern) {
        assertThat(locator).hasText(pattern);
    }

    public void assertValue(Locator locator, String expected) {
        assertThat(locator).hasValue(expected);
    }

    public void assertAttribute(Locator locator, String name, String expected) {
        assertThat(locator).hasAttribute(name, expected);
    }

    /** Matches one class among several, for example "active" on class="tab active". */
    public void assertHasClass(Locator locator, String className) {
        assertThat(locator).hasClass(Pattern.compile("(^|\\s)" + Pattern.quote(className) + "(\\s|$)"));
    }

    public void assertCss(Locator locator, String property, String expected) {
        assertThat(locator).hasCSS(property, expected);
    }

    public void assertCount(Locator locator, int expected) {
        assertThat(locator).hasCount(expected);
    }

    public void assertInViewport(Locator locator) {
        assertThat(locator).isInViewport();
    }

    /** In the DOM, whether or not it is visible. */
    public void assertAttached(Locator locator) {
        assertThat(locator).isAttached();
    }
}
