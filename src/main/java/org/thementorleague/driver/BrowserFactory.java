package org.thementorleague.driver;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import org.thementorleague.config.ConfigReader;

/** Launches the browser named in the config. */
public final class BrowserFactory {

    private BrowserFactory() {
    }

    public static Browser launchBrowser(Playwright playwright) {
        String browserName = ConfigReader.get("browser").toLowerCase();
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions()
                .setHeadless(ConfigReader.getBoolean("headless"))
                .setSlowMo(ConfigReader.getInt("slowMo"));

        switch (browserName) {
            case "chromium":
                return playwright.chromium().launch(options);
            case "chrome":
                return playwright.chromium().launch(options.setChannel("chrome"));
            case "edge":
                return playwright.chromium().launch(options.setChannel("msedge"));
            case "firefox":
                return playwright.firefox().launch(options);
            case "webkit":
                return playwright.webkit().launch(options);
            default:
                throw new IllegalArgumentException("Unsupported browser '" + browserName
                        + "'. Use chromium, chrome, edge, firefox or webkit.");
        }
    }
}
