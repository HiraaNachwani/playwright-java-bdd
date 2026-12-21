package org.thementorleague.bdd.steps;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.thementorleague.auth.LoginStateCache;
import org.thementorleague.bdd.context.ScenarioContext;
import org.thementorleague.config.User;
import org.thementorleague.driver.BrowserSession;
import org.thementorleague.pages.DashboardPage;
import org.thementorleague.pages.LoginPage;

import java.nio.file.Path;
import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class LoginSteps {

    private final BrowserSession browser;
    private final ScenarioContext context;

    public LoginSteps(BrowserSession browser, ScenarioContext context) {
        this.browser = browser;
        this.context = context;
    }

    @Given("I am on the login page")
    public void openLoginPage() {
        loginPage().open();
    }

    /** Skips the login form: reuses a login saved earlier in this run. Must be the scenario's first browser step. */
    @Given("I am logged in as the {user} user")
    public void alreadyLoggedInAs(User user) {
        Path loginState = LoginStateCache.stateFor(user, browser.browser());
        new DashboardPage(browser.openLoggedIn(loginState)).openDirectly();
        context.setCurrentUser(user);
    }

    @When("I log in as the {user} user")
    public void logInAs(User user) {
        loginPage().login(user.username(), user.password());
        context.setCurrentUser(user);
    }

    @When("I log in with username {string} and password {string}")
    public void logInWith(String username, String password) {
        loginPage().login(username, password);
    }

    @When("I submit the empty login form")
    public void submitEmptyForm() {
        loginPage().login("", "");
    }

    @Then("I see the login error(s):")
    public void seeLoginErrors(List<String> expectedErrors) {
        assertThat(loginPage().errors()).hasText(expectedErrors.toArray(new String[0]));
    }

    @Then("I see the login error {string}")
    public void seeLoginError(String expectedError) {
        seeLoginErrors(List.of(expectedError));
    }

    @Then("I see the login message {string}")
    public void seeLoginMessage(String expectedMessage) {
        assertThat(loginPage().message()).hasText(expectedMessage);
    }

    @Then("I can log in again")
    public void canLogInAgain() {
        assertThat(loginPage().loginButton()).isVisible();
    }

    // Created on use, not in the constructor: the page exists only after the @Before hook has run
    private LoginPage loginPage() {
        return new LoginPage(browser.page());
    }
}
