package org.thementorleague.auth;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import org.thementorleague.config.User;
import org.thementorleague.pages.DashboardPage;
import org.thementorleague.pages.LoginPage;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ConcurrentHashMap;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Logs each user in once per test run and saves the result, so other scenarios can start
 * already logged in instead of going through the login form every time.
 *
 * Playwright's storage state holds cookies and localStorage, but not sessionStorage. The practice
 * site keeps the login in localStorage only when "Keep me logged in" is ticked, so the login here
 * ticks it.
 */
public final class LoginStateCache {

    private static final Path DIR = Paths.get("target", "auth");

    // One file per user. Kept in memory, not reused from disk, so a run never starts from a stale login
    private static final ConcurrentHashMap<String, Path> STATES = new ConcurrentHashMap<>();

    private LoginStateCache() {
    }

    /**
     * The saved login for the user, created with the given browser the first time it is asked for.
     * When parallel scenarios ask for the same user at once, one logs in and the others wait for it.
     */
    public static Path stateFor(User user, Browser browser) {
        return STATES.computeIfAbsent(user.username(), name -> logInAndSave(user, browser));
    }

    private static Path logInAndSave(User user, Browser browser) {
        Path file = DIR.resolve(user.username() + ".json");
        try (BrowserContext context = browser.newContext()) {
            Page page = context.newPage();
            new LoginPage(page).open().loginAndStayLoggedIn(user.username(), user.password());
            // Fail here, with a clear cause, rather than in every scenario that uses the state
            assertThat(new DashboardPage(page).loggedInUser()).isVisible();
            context.storageState(new BrowserContext.StorageStateOptions().setPath(file));
        }
        return file;
    }
}
