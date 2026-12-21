package org.thementorleague.bdd.backbase;

import com.microsoft.playwright.*;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.nio.file.Paths;
import java.util.regex.Pattern;

/**
 * Reference sheet of everyday Playwright operations. The selectors are examples, so this is not
 * meant to run from top to bottom. BasePage wraps each operation, and
 * docs/Playwright-Java-Operations-Guide.md explains them.
 */
public class Interview {

    public static void main(String[] args) {
        System.out.println("Test Start");

        //Playwright & BrowserType Selection
        Playwright playwright = Playwright.create();
        BrowserType browserType = playwright.chromium();

        //LaunchOptions with BrowserType
        BrowserType.LaunchOptions launchOptions = new BrowserType.LaunchOptions()
                .setHeadless(false)
                .setSlowMo(1000);
        Browser browser = browserType.launch(launchOptions);


        //Context with NewContextOptions
        Browser.NewContextOptions newContextOptions = new Browser.NewContextOptions()
                .setViewportSize(1920, 1080)   // or setViewportSize(null) to follow the window size
                .setIgnoreHTTPSErrors(true);
        BrowserContext context = browser.newContext(newContextOptions);

        //start Tracing
        context.tracing().start(new Tracing.StartOptions()
                .setSnapshots(true)
                .setScreenshots(true)
                .setSources(true));

        Page page = context.newPage();

        //SetDefaultTimeout
        page.setDefaultNavigationTimeout(90000);
        page.setDefaultTimeout(60000);


        //Navigate
        page.navigate("https://hiraanachwani.com");

        //click operation on any webelement
        page.locator("#login-submit").click();

        //radio button or checkbox: check() makes sure it ends up ticked; click() would untick a ticked box
        page.locator("#login-remember").check();
        page.locator("#login-remember").uncheck();

        //setText for all Input fields: fill() clears the field first
        Locator locator = page.locator("//input[@id='username']");
        locator.fill("admin");

        //Upload files for element with input tag (works even when the input is hidden)
        page.locator("input[type=file]").setInputFiles(Paths.get("src/test/resources/files/sample.pdf"));

        //upload files without input tag: start listening, then click the button that opens the chooser
        FileChooser fileChooser = page.waitForFileChooser(() -> {
            page.locator("#upload-button").click();
        });
        fileChooser.setFiles(Paths.get("src/test/resources/files/sample.pdf"));

        //Handling and saving downloaded files: the temporary copy is deleted when the context closes
        Download download = page.waitForDownload(() -> {
            page.locator("#download-link").click();
        });
        download.saveAs(Paths.get("target", "downloads", download.suggestedFilename()));

        //Handle alerts/Dialogs
        //Register the handler BEFORE the action that opens the dialog, and answer it only once.
        //Without a handler Playwright dismisses dialogs by itself.
        page.onceDialog(dialog -> {
            System.out.println(dialog.type() + ": " + dialog.message());
            dialog.accept();                     // OK
            // dialog.dismiss();                 // or Cancel
            // dialog.accept("This is handled"); // or type an answer into a prompt
        });
        page.locator("#delete-button").click();  // the action that opens the dialog

        //Screenshot
        Page.ScreenshotOptions screenshotOptions = new Page.ScreenshotOptions()
                .setFullPage(true)
                .setPath(Paths.get("target", "screenshots", "home.png"));
        page.screenshot(screenshotOptions);


        //Handling Frame
        //FrameLocator (preferred): waits for the frame, no switching in and out
        FrameLocator frameLocator = page.frameLocator("#payment-frame");
        frameLocator.getByLabel("Card number").fill("4242 4242 4242 4242");
        frameLocator.getByText("Pay").click();

        //Nested frame
        page.frameLocator("#outer-frame").frameLocator("#inner-frame").getByText("Pay").click();

        //Frame object by name or URL: does not wait, and returns null if the frame is not there yet
        Frame frameByName = page.frame("payment");
        if (frameByName != null) {
            frameByName.getByLabel("Card number").fill("4242 4242 4242 4242");
        }
        Frame frameByUrl = page.frameByUrl(Pattern.compile(".*/checkout.*"));
        if (frameByUrl != null) {
            frameByUrl.getByText("Pay").click();
        }

        //Multiple Tabs and windows: waitForPage RETURNS the tab the click opened
        Page newTab = context.waitForPage(() -> {
            page.locator("a[target=_blank]").click();
        });
        newTab.waitForLoadState();
        System.out.println("New tab: " + newTab.title());
        page.bringToFront();   // back to the first tab
        newTab.close();

        //running JavaScript: getElementById, and pass values in as an argument
        page.evaluate("id => document.getElementById(id).click()", "menu-button");
        Object storedLogin = page.evaluate("key => localStorage.getItem(key)", "practice-login");

        //Ajax Element: describe the item and let Playwright wait for it to appear
        Locator listItems = page.locator("ul#results li");
        listItems.filter(new Locator.FilterOptions().setHasText("text")).click();

        //If you must loop: count() does not wait, so wait for the list to load first
        PlaywrightAssertions.assertThat(listItems.first()).isVisible();
        for (int i = 0; i < listItems.count(); i++) {
            if (listItems.nth(i).innerText().equals("text")) {
                listItems.nth(i).click();
                break;
            }
        }

        //Shadow DOM
        //CSS and getBy... locators enter open shadow roots automatically: no need to find the host first.
        //XPath does not enter shadow roots, and closed shadow roots cannot be reached at all.
        page.locator("my-login-form input[name=user]").fill("admin");
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Submit")).click();

        //Keyboard Actions
        page.keyboard().press("Enter");            // on whatever has focus
        locator.press("ControlOrMeta+A");          // Ctrl on Windows/Linux, Cmd on macOS
        page.keyboard().down("Shift");             // hold...
        page.locator("li").nth(3).click();         // ...while doing something
        page.keyboard().up("Shift");               // ...then release
        locator.pressSequentially("admin",         // type key by key, for fields that react to each key
                new Locator.PressSequentiallyOptions().setDelay(100));

        //Mouse Action: always move, down, move, up
        BoundingBox box = page.locator("#slider-handle").boundingBox();
        page.mouse().move(box.x + box.width / 2, box.y + box.height / 2);
        page.mouse().down();
        page.mouse().move(box.x + 200, box.y + box.height / 2, new Mouse.MoveOptions().setSteps(10));
        page.mouse().up();
        page.mouse().wheel(0, 500);                // scroll down 500 px


        //hover
        locator.hover();

        //Drag and Drop
        page.locator("#drag-source").dragTo(page.locator("#drop-target"));

        //setTimeout for Particular locator
        locator.waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
                        .setTimeout(2000));


        //assertions: each line is a separate example; they retry until they pass or 5 s pass
        PlaywrightAssertions.assertThat(page).hasTitle("Test Automation Practice | Hiraa Nachwani");
        PlaywrightAssertions.assertThat(page).hasURL(Pattern.compile(".*/practice/.*"));
        PlaywrightAssertions.assertThat(locator).isVisible();
        PlaywrightAssertions.assertThat(locator).isDisabled();
        PlaywrightAssertions.assertThat(locator).isEnabled();
        PlaywrightAssertions.assertThat(locator).isEditable();
        PlaywrightAssertions.assertThat(locator).isChecked();
        PlaywrightAssertions.assertThat(locator).isEmpty();
        PlaywrightAssertions.assertThat(locator).isFocused();
        PlaywrightAssertions.assertThat(locator).isHidden();

        PlaywrightAssertions.assertThat(locator).containsText(Pattern.compile("Logged in as \\w+"));
        PlaywrightAssertions.assertThat(locator).hasText("Logged in as admin");
        PlaywrightAssertions.assertThat(locator).hasAttribute("value", "admin");
        PlaywrightAssertions.assertThat(locator).hasValue("admin");
        PlaywrightAssertions.assertThat(listItems).hasCount(5);
        PlaywrightAssertions.assertThat(locator).not().isEnabled();



        //stop Tracing: without this the trace is never saved
        context.tracing().stop(new Tracing.StopOptions().setPath(Paths.get("target", "traces", "trace.zip")));

        //close Playwright
        page.close();
        context.close();
        browser.close();
        playwright.close();

        System.out.println("Test Finish");

    }
}
