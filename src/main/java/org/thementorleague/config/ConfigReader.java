package org.thementorleague.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Properties;

/**
 * Reads the settings. The first place that has the key wins:
 * system property, TEST_* environment variable, config/&lt;env&gt;.properties, config/default.properties.
 */
public final class ConfigReader {

    private static final Properties DEFAULTS = load("default");
    private static final Properties ENVIRONMENT = load(get("env"));

    private ConfigReader() {
    }

    public static String get(String key) {
        String value = blankToNull(System.getProperty(key));
        if (value == null) {
            // CI sets a variable to "" when its secret isn't defined, so blank counts as not set
            value = blankToNull(System.getenv(environmentVariable(key)));
        }
        // ENVIRONMENT is still null while "env" itself is being read
        if (value == null && ENVIRONMENT != null) {
            value = ENVIRONMENT.getProperty(key);
        }
        if (value == null) {
            value = DEFAULTS.getProperty(key);
        }
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing config value '" + key + "'. Set it in src/main/resources/config, "
                    + "with -D" + key + "=... or as " + environmentVariable(key));
        }
        return value.trim();
    }

    public static int getInt(String key) {
        return Integer.parseInt(get(key));
    }

    public static boolean getBoolean(String key) {
        return Boolean.parseBoolean(get(key));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** user.admin.password becomes TEST_USER_ADMIN_PASSWORD. */
    private static String environmentVariable(String key) {
        return "TEST_" + key.toUpperCase(Locale.ROOT).replace('.', '_');
    }

    private static Properties load(String name) {
        String file = "config/" + name + ".properties";
        Properties properties = new Properties();
        try (InputStream input = ConfigReader.class.getClassLoader().getResourceAsStream(file)) {
            if (input == null) {
                throw new IllegalStateException(file + " not found on the classpath");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + file, e);
        }
        return properties;
    }
}
