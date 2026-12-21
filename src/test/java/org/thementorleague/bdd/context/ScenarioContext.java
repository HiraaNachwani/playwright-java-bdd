package org.thementorleague.bdd.context;

import com.microsoft.playwright.APIResponse;
import org.thementorleague.config.User;

/** Data that one step saves for a later step. PicoContainer creates a new one for every scenario. */
public class ScenarioContext {

    private User currentUser;
    private APIResponse lastResponse;

    public User currentUser() {
        if (currentUser == null) {
            throw new IllegalStateException("No user has logged in yet in this scenario");
        }
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    public APIResponse lastResponse() {
        if (lastResponse == null) {
            throw new IllegalStateException("No request has been sent yet in this scenario");
        }
        return lastResponse;
    }

    public void setLastResponse(APIResponse lastResponse) {
        this.lastResponse = lastResponse;
    }
}
