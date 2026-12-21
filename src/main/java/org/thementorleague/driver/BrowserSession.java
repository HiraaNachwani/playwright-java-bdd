package org.thementorleague.driver;

import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;
import org.thementorleague.config.ConfigReader;

import java.nio.file.Path;

/**
 * The browser and API client belonging to one scenario.
 *
 * Playwright is not thread-safe and scenarios run in parallel, so each scenario gets its own
 * Playwright, browser, context and page. PicoContainer creates one session per scenario and
 * shares it between the hooks and step classes, so no static or ThreadLocal fields are needed.
 *
 * The browser starts only when a step first needs it, so API-only scenarios never launch one.
 */
public class BrowserSession {

    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;
    private APIRequestContext api;

    public void open() {
        playwright = Playwright.create();
    }

    /** Launches the browser on first use. */
    public Browser browser() {
        if (browser == null) {
            browser = BrowserFactory.launchBrowser(playwright());
        }
        return browser;
    }

    /** Opens a logged-out page on first use. */
    public Page page() {
        if (page == null) {
            startContext(null);
        }
        return page;
    }

    /**
     * Opens the page with the cookies and local storage saved in the file, so it starts logged in.
     * Must come before anything else in the scenario uses the page.
     */
    public Page openLoggedIn(Path loginState) {
        if (context != null) {
            throw new IllegalStateException("The page is already open. Log in from saved state before any other browser step.");
        }
        startContext(loginState);
        return page;
    }

    /** Sends HTTP requests without a browser. Relative paths are resolved against baseUrl. */
    public APIRequestContext api() {
        if (api == null) {
            api = playwright().request().newContext(new APIRequest.NewContextOptions()
                    .setBaseURL(ConfigReader.get("baseUrl")));
        }
        return api;
    }

    /** False if no page was opened, for example in an API-only scenario. */
    public boolean isOpen() {
        return page != null;
    }

    public byte[] screenshot() {
        return page().screenshot();
    }

    public void saveTrace(Path file) {
        context.tracing().stop(new Tracing.StopOptions().setPath(file));
    }

    public void close() {
        try {
            if (api != null) {
                api.dispose();
            }
        } finally {
            if (playwright != null) {
                playwright.close(); // also closes the browser and context
            }
        }
    }

    private void startContext(Path loginState) {
        Browser.NewContextOptions options = new Browser.NewContextOptions().setViewportSize(
                ConfigReader.getInt("viewportWidth"), ConfigReader.getInt("viewportHeight"));
        if (loginState != null) {
            options.setStorageStatePath(loginState);
        }
        context = browser().newContext(options);
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true));
        page = context.newPage();
    }

    private Playwright playwright() {
        if (playwright == null) {
            throw new IllegalStateException("The session is not open. Is the Hooks class on the glue path?");
        }
        return playwright;
    }
}
