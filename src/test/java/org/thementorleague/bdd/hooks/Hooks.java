package org.thementorleague.bdd.hooks;

import io.cucumber.java.After;
import io.cucumber.java.AfterAll;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.thementorleague.driver.BrowserSession;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Opens a browser before each scenario, and saves evidence and cleans up after it. */
public class Hooks {

    private static final Logger LOG = LoggerFactory.getLogger(Hooks.class);
    private static final AtomicBoolean ANY_SCENARIO_RAN = new AtomicBoolean();

    private final BrowserSession browser;

    public Hooks(BrowserSession browser) {
        this.browser = browser;
    }

    @Before
    public void openBrowser(Scenario scenario) {
        ANY_SCENARIO_RAN.set(true);
        MDC.put("scenario", scenario.getName());
        LOG.info("Started");
        browser.open();
    }

    @After
    public void closeBrowser(Scenario scenario) {
        try {
            if (scenario.isFailed() && browser.isOpen()) {
                saveEvidence(scenario);
            }
        } finally {
            try {
                browser.close();
            } finally {
                LOG.info("Finished: {}", scenario.getStatus());
                MDC.remove("scenario");
            }
        }
    }

    /** Without this check, a misspelt tag skips every scenario and the build still passes. */
    @AfterAll
    public static void failIfNothingRan() {
        if (!ANY_SCENARIO_RAN.get()) {
            throw new IllegalStateException("No scenarios ran. Check the value of cucumber.filter.tags");
        }
    }

    private void saveEvidence(Scenario scenario) {
        // The id keeps Scenario Outline rows from overwriting each other's traces
        String name = scenario.getName().replaceAll("[^A-Za-z0-9]+", "-")
                + "-" + UUID.randomUUID().toString().substring(0, 8);
        Path trace = Paths.get("target", "traces", name + ".zip");
        // Save the trace first: it is still useful if the screenshot fails
        browser.saveTrace(trace);
        LOG.error("Failed. Trace saved to {}", trace);
        scenario.log("Trace: " + trace);
        scenario.attach(browser.screenshot(), "image/png", "Screenshot at failure");
    }
}
