package com.nexthorizon.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Loads external Oracle JDBC, security, application URL, and SMTP configuration.
 * Canonical precedence:
 *   1. Environment variable override for a specific key (e.g., NH_DB_URL, NH_SMTP_PASSWORD)
 *   2. External properties file specified by:
 *        - JVM system property: -Dnh.config.path=/path/to/db.properties
 *        - Environment variable: NH_CONFIG_PATH
 *   3. Built-in safe default value (never secrets)
 */
public final class AppConfig {
    public static final String CONFIG_SYS_PROP = "nh.config.path";
    public static final String CONFIG_ENV_VAR = "NH_CONFIG_PATH";

    private static volatile Properties props = loadProperties();

    private AppConfig() {
    }

    private static Properties loadProperties() {
        Properties loaded = new Properties();
        String configPath = resolveConfigPath(System.getProperty(CONFIG_SYS_PROP), System.getenv(CONFIG_ENV_VAR));
        if (configPath != null) {
            Path path = Path.of(configPath);
            if (!Files.isReadable(path)) {
                System.err.println("[NextHorizon] Configured properties file is not readable: " + path.getFileName());
                return loaded;
            }
            try (InputStream in = Files.newInputStream(path)) {
                loaded.load(in);
            } catch (IOException ex) {
                System.err.println("[NextHorizon] Could not read external config file: " + ex.getClass().getSimpleName());
            }
        }
        return loaded;
    }

    public static String resolveConfigPath(String systemPropValue, String envValue) {
        if (systemPropValue != null && !systemPropValue.isBlank()) {
            return systemPropValue.trim();
        }
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        return null;
    }

    /**
     * Reloads configuration from disk (used after external config updates or in unit tests).
     */
    public static void reload() {
        props = loadProperties();
    }

    /**
     * Replaces in-memory properties (package/unit-test support; never stores secrets in code).
     */
    public static void overridePropertiesForTesting(Properties testProps) {
        Properties copy = new Properties();
        if (testProps != null) {
            copy.putAll(testProps);
        }
        props = copy;
    }

    public static String get(String key, String envFallback, String defaultValue) {
        String envVal = envFallback != null ? System.getenv(envFallback) : null;
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(key);
        if (propVal != null && !propVal.isBlank()) {
            return propVal.trim();
        }
        return defaultValue;
    }

    public static String getRequired(String key, String envFallback) {
        String val = get(key, envFallback, null);
        if (val == null || val.isBlank()) {
            throw new IllegalStateException(
                "Missing required configuration '" + key + "' (or env '" + envFallback + "'). "
                + "Configure external db.properties via -D" + CONFIG_SYS_PROP + " or " + CONFIG_ENV_VAR + "."
            );
        }
        return val;
    }

    public static int getInt(String key, String envFallback, int defaultValue) {
        String val = get(key, envFallback, null);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    public static boolean getBoolean(String key, String envFallback, boolean defaultValue) {
        String val = get(key, envFallback, null);
        return val == null ? defaultValue : Boolean.parseBoolean(val);
    }

    public static String getAdminBootstrapToken() {
        return get("admin.bootstrap.token", "NH_ADMIN_BOOTSTRAP_TOKEN", "");
    }

    public static String getAppBaseUrl() {
        String url = get("app.baseUrl", "NH_APP_BASE_URL", "http://localhost:8080");
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public static boolean isCookieSecure() {
        return getBoolean("security.cookie.secure", "NH_COOKIE_SECURE", false);
    }

    public static String getAllowedCorsOrigins() {
        return get("security.cors.allowedOrigins", "NH_CORS_ALLOWED_ORIGINS", "http://localhost:3000,http://localhost:8080");
    }

    // SMTP configuration for password recovery emails
    public static boolean isSmtpEnabled() {
        return getBoolean("smtp.enabled", "NH_SMTP_ENABLED", false);
    }

    public static String getSmtpHost() {
        return get("smtp.host", "NH_SMTP_HOST", "");
    }

    public static int getSmtpPort() {
        return getInt("smtp.port", "NH_SMTP_PORT", 587);
    }

    public static String getSmtpUsername() {
        return get("smtp.username", "NH_SMTP_USERNAME", "");
    }

    public static String getSmtpPassword() {
        return get("smtp.password", "NH_SMTP_PASSWORD", "");
    }

    public static String getSmtpFrom() {
        return get("smtp.from", "NH_SMTP_FROM", "");
    }

    public static boolean isSmtpStartTls() {
        return getBoolean("smtp.starttls", "NH_SMTP_STARTTLS", true);
    }

    public static boolean isSmtpSsl() {
        return getBoolean("smtp.ssl", "NH_SMTP_SSL", false);
    }

    public static int getSmtpTimeoutMs() {
        return Math.max(1000, getInt("smtp.timeoutMs", "NH_SMTP_TIMEOUT_MS", 10000));
    }

    /**
     * Validates whether SMTP settings are complete enough to attempt password recovery delivery.
     */
    public static boolean isSmtpConfigured() {
        if (!isSmtpEnabled()) {
            return false;
        }
        String host = getSmtpHost();
        String from = getSmtpFrom();
        int port = getSmtpPort();
        if (host == null || host.isBlank() || from == null || from.isBlank() || port < 1 || port > 65535) {
            return false;
        }
        String username = getSmtpUsername();
        if (username != null && !username.isBlank()) {
            String password = getSmtpPassword();
            return password != null && !password.isBlank();
        }
        return true;
    }
}
