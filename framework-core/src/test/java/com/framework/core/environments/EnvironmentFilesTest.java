package com.framework.core.environments;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/** Checks every environment file (dev, uat, prod) has the settings the framework needs. */
class EnvironmentFilesTest {

    private static final List<String> ENVIRONMENTS = List.of("dev", "uat", "prod");
    private static final List<String> REQUIRED = List.of(
            "env.name", "env.readOnly", "app.baseUrl", "app.username", "app.password", "db.url", "db.user", "db.password");

    static Properties load(String env) {
        Properties props = new Properties();
        try (InputStream in = EnvironmentFilesTest.class.getClassLoader()
                .getResourceAsStream("environments/" + env + ".properties")) {
            assertTrue(in != null, "missing environments/" + env + ".properties");
            props.load(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return props;
    }

    @TestFactory
    Stream<DynamicTest> everyEnvironmentHasRequiredSettings() {
        return ENVIRONMENTS.stream().map(env -> dynamicTest(env, () -> {
            Properties props = load(env);
            for (String key : REQUIRED) {
                assertFalse(props.getProperty(key, "").isBlank(), env + ": " + key + " is missing");
            }
            assertEquals(env, props.getProperty("env.name"), env + ": env.name must match the file name");
        }));
    }

    @Test
    void passwordsAreStoredEncrypted() {
        for (String env : ENVIRONMENTS) {
            String password = load(env).getProperty("app.password");
            assertTrue(password.startsWith("ENC(") && password.endsWith(")"),
                    env + ": app.password must be stored as ENC(...), never plain text");
            String dbPassword = load(env).getProperty("db.password");
            assertTrue(dbPassword.startsWith("ENC(") && dbPassword.endsWith(")"),
                    env + ": db.password must be stored as ENC(...)");
        }
    }

    @Test
    void productionIsReadOnlyAndNonProductionIsNot() {
        assertEquals("true", load("prod").getProperty("env.readOnly"));
        assertEquals("false", load("dev").getProperty("env.readOnly"));
        assertEquals("false", load("uat").getProperty("env.readOnly"));
    }

    @Test
    void writesAreBlockedWhenEnvironmentIsReadOnly() {
        System.setProperty("env.readOnly", "true");
        try {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                    () -> com.framework.core.config.FrameworkConfig.requireWritable("test write"));
        } finally {
            System.clearProperty("env.readOnly");
        }
        // With read-only off, the same call passes.
        System.setProperty("env.readOnly", "false");
        try {
            com.framework.core.config.FrameworkConfig.requireWritable("test write");
        } finally {
            System.clearProperty("env.readOnly");
        }
    }
}
