package org.thementorleague.bdd.steps;

import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.thementorleague.bdd.context.ScenarioContext;
import org.thementorleague.driver.BrowserSession;
import org.thementorleague.pages.DashboardPage;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class DashboardSteps {

    private final BrowserSession browser;
    private final ScenarioContext context;

    public DashboardSteps(BrowserSession browser, ScenarioContext context) {
        this.browser = browser;
        this.context = context;
    }

    @When("I open the dashboard without logging in")
    public void openDashboardDirectly() {
        dashboardPage().openDirectly();
    }

    @When("I log out")
    public void logOut() {
        dashboardPage().logout();
    }

    @Then("the dashboard shows that I am logged in")
    public void dashboardShowsCurrentUser() {
        assertThat(dashboardPage().loggedInUser()).hasText("Logged in as " + context.currentUser().username());
    }

    @Then("the dashboard is not shown")
    public void dashboardIsNotShown() {
        assertThat(dashboardPage().loggedInUser()).not().isVisible();
    }

    @Then("my role is {string}")
    public void roleIs(String expectedRole) {
        assertThat(dashboardPage().role()).hasText("Role: " + expectedRole);
    }

    @Then("I can see the admin tools")
    public void adminToolsAreVisible() {
        assertThat(dashboardPage().adminTools()).isVisible();
    }

    @Then("I cannot see the admin tools")
    public void adminToolsAreHidden() {
        assertThat(dashboardPage().adminTools()).not().isVisible();
    }

    private DashboardPage dashboardPage() {
        return new DashboardPage(browser.page());
    }
}
