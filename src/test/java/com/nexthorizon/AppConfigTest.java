package com.nexthorizon;

import com.nexthorizon.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @AfterEach
    void resetConfig() {
        AppConfig.overridePropertiesForTesting(new Properties());
    }

    @Test
    void resolvesCanonicalConfigPathPrecedence() {
        assertEquals("C:\\cfg\\db.properties",
            AppConfig.resolveConfigPath("C:\\cfg\\db.properties", "/env/db.properties"));
        assertEquals("/env/db.properties",
            AppConfig.resolveConfigPath("  ", "/env/db.properties"));
        assertNull(AppConfig.resolveConfigPath("", "   "));
        assertEquals("nh.config.path", AppConfig.CONFIG_SYS_PROP);
        assertEquals("NH_CONFIG_PATH", AppConfig.CONFIG_ENV_VAR);
    }

    @Test
    void readsCanonicalPoolAndBaseUrlProperties() {
        Properties props = new Properties();
        props.setProperty("db.pool.initialSize", "3");
        props.setProperty("db.pool.minSize", "4");
        props.setProperty("db.pool.maxSize", "20");
        props.setProperty("db.pool.connectionWaitTimeout", "15");
        props.setProperty("app.baseUrl", "http://localhost:8080/next-horizon/");
        AppConfig.overridePropertiesForTesting(props);

        assertEquals(3, AppConfig.getInt("db.pool.initialSize", null, 2));
        assertEquals(4, AppConfig.getInt("db.pool.minSize", null, 2));
        assertEquals(20, AppConfig.getInt("db.pool.maxSize", null, 15));
        assertEquals(15, AppConfig.getInt("db.pool.connectionWaitTimeout", null, 10));
        assertEquals("http://localhost:8080/next-horizon", AppConfig.getAppBaseUrl());
    }

    @Test
    void validatesSmtpConfigurationCompleteness() {
        Properties props = new Properties();
        AppConfig.overridePropertiesForTesting(props);
        assertFalse(AppConfig.isSmtpConfigured());

        props.setProperty("smtp.enabled", "true");
        props.setProperty("smtp.host", "smtp.example.org");
        props.setProperty("smtp.from", "no-reply@example.org");
        props.setProperty("smtp.port", "587");
        AppConfig.overridePropertiesForTesting(props);
        assertTrue(AppConfig.isSmtpConfigured());

        // Username without password must fail completeness check
        props.setProperty("smtp.username", "mailer-user");
        props.setProperty("smtp.password", "");
        AppConfig.overridePropertiesForTesting(props);
        assertFalse(AppConfig.isSmtpConfigured());

        props.setProperty("smtp.password", "test-secret-placeholder");
        AppConfig.overridePropertiesForTesting(props);
        assertTrue(AppConfig.isSmtpConfigured());

        // Out-of-range port must fail completeness check
        props.setProperty("smtp.port", "70000");
        AppConfig.overridePropertiesForTesting(props);
        assertFalse(AppConfig.isSmtpConfigured());
    }
}
