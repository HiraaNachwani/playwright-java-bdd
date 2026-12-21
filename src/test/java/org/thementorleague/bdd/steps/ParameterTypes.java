package org.thementorleague.bdd.steps;

import io.cucumber.java.ParameterType;
import org.thementorleague.config.User;

/** Custom types for Cucumber expressions. */
public class ParameterTypes {

    /** Turns the word before "user" in a step, such as "the admin user", into that user's credentials. */
    @ParameterType("admin|student|locked")
    public User user(String role) {
        return User.withRole(role);
    }
}
