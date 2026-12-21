package org.thementorleague.bdd.steps;

import com.microsoft.playwright.APIResponse;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.thementorleague.api.ApiClient;
import org.thementorleague.bdd.context.ScenarioContext;
import org.thementorleague.driver.BrowserSession;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class ApiSteps {

    private final BrowserSession browser;
    private final ScenarioContext context;

    public ApiSteps(BrowserSession browser, ScenarioContext context) {
        this.browser = browser;
        this.context = context;
    }

    @When("I send a GET request to {string}")
    public void sendGet(String path) {
        context.setLastResponse(api().get(path));
    }

    @Then("the response is successful")
    public void responseIsSuccessful() {
        // isOK passes for any status from 200 to 299
        assertThat(context.lastResponse()).isOK();
    }

    @Then("the response status is {int}")
    public void responseStatusIs(int expected) {
        APIResponse response = context.lastResponse();
        if (response.status() != expected) {
            throw new AssertionError("Expected status " + expected + " from " + response.url()
                    + " but got " + response.status() + " " + response.statusText());
        }
    }

    @Then("the response body contains {string}")
    public void responseBodyContains(String expected) {
        APIResponse response = context.lastResponse();
        if (!response.text().contains(expected)) {
            throw new AssertionError("The response from " + response.url() + " does not contain \"" + expected + "\"");
        }
    }

    private ApiClient api() {
        return new ApiClient(browser.api());
    }
}
