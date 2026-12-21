package org.thementorleague.config;

/** A test user, looked up by role so that feature files never contain real credentials. */
public final class User {

    private final String username;
    private final String password;

    private User(String username, String password) {
        this.username = username;
        this.password = password;
    }

    /** Reads user.&lt;role&gt;.username and user.&lt;role&gt;.password from the config. */
    public static User withRole(String role) {
        return new User(ConfigReader.get("user." + role + ".username"), ConfigReader.get("user." + role + ".password"));
    }

    public String username() {
        return username;
    }

    public String password() {
        return password;
    }
}
