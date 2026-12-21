package org.thementorleague.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class LoginPage extends BasePage {

    private final Locator usernameInput;
    private final Locator passwordInput;
    private final Locator rememberMe;
    private final Locator loginButton;
    private final Locator errors;
    private final Locator message;

    public LoginPage(Page page) {
        super(page);
        usernameInput = page.getByLabel("Username");
        passwordInput = page.getByLabel("Password");
        rememberMe = page.getByLabel("Keep me logged in");
        loginButton = button("Log in");
        errors = testId("login-errors").getByRole(AriaRole.LISTITEM);
        message = testId("login-message");
    }

    /** Opens the login page from the practice home page, as a user would. */
    public LoginPage open() {
        navigateTo("/practice/");
        assertThat(page).hasTitle("Test Automation Practice | Hiraa Nachwani");
        page.getByText("login flow").click();
        // Wait for the full load so the form's JS submit handler is attached before we use it
        waitForPath("/practice/login");
        return this;
    }

    public void login(String username, String password) {
        usernameInput.fill(username);
        passwordInput.fill(password);
        loginButton.click();
    }

    /**
     * Logs in with "Keep me logged in" ticked and waits for the dashboard. The site then keeps the
     * login in local storage rather than session storage, which Playwright can save and reuse.
     */
    public void loginAndStayLoggedIn(String username, String password) {
        usernameInput.fill(username);
        passwordInput.fill(password);
        rememberMe.check();
        loginButton.click();
        waitForPath("/practice/login/dashboard");
    }

    public Locator loginButton() {
        return loginButton;
    }

    public Locator errors() {
        return errors;
    }

    public Locator message() {
        return message;
    }
}
