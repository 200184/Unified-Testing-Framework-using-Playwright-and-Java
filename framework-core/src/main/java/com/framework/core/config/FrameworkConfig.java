package com.framework.core.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Properties;

/**
 * Single place to read configuration for every module.
 *
 * Resolution order (first match wins):
 *   1. JVM system property   (-Dkey=value)
 *   2. Environment variable  (key upper-cased, dots become underscores: app.baseUrl -> APP_BASEURL)
 *   3. Environment file      (-Denv=dev loads environments/dev.properties from the classpath)
 *   4. framework.properties  (classpath defaults)
 */
public final class FrameworkConfig {

    private static final Properties DEFAULTS = load("framework.properties");
    private static final Properties ENV_FILE = loadEnvironmentFile();

    private FrameworkConfig() {
    }

    public static String get(String key) {
        return get(key, "");
    }

    private static final Map<String, String> DECRYPTED = new ConcurrentHashMap<>();

    public static String get(String key, String defaultValue) {
        String value = System.getProperty(key);
        if (isBlank(value)) {
            value = System.getenv(toEnvName(key));
        }
        if (isBlank(value)) {
            value = ENV_FILE.getProperty(key);
        }
        if (isBlank(value)) {
            value = DEFAULTS.getProperty(key);
        }
        if (isBlank(value)) {
            return defaultValue;
        }
        value = value.trim();
        if (SecretCipher.isEncrypted(value)) {
            return DECRYPTED.computeIfAbsent(value, v -> decryptOrFail(key, v));
        }
        return value;
    }

    private static String decryptOrFail(String key, String encrypted) {
        if (encrypted.contains("REPLACE_WITH")) {
            throw new IllegalStateException("'" + key + "' still holds a placeholder. Encrypt the real value with "
                    + "scripts/encrypt-secret.sh and put the ENC(...) result in the environment file.");
        }
        String masterKey = SecretCipher.masterKeyFromEnvironment();
        if (masterKey == null) {
            throw new IllegalStateException("'" + key + "' is encrypted but " + SecretCipher.MASTER_KEY_ENV
                    + " is not set");
        }
        try {
            return SecretCipher.decrypt(encrypted, masterKey);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new IllegalStateException("'" + key + "' could not be decrypted (environment '"
                    + environmentName() + "'): " + e.getMessage(), e);
        }
    }

    /** Name of the active environment from its file (env.name), or "default". */
    public static String environmentName() {
        return get("env.name", "default");
    }

    /** True when the active environment is read-only (for example prod). */
    public static boolean isReadOnly() {
        return getBoolean("env.readOnly", false);
    }

    /**
     * Safety net: fails when a test tries to write data in a read-only environment.
     * Called by the DB and API clients before any write, and by tests that create data.
     */
    public static void requireWritable(String action) {
        if (isReadOnly()) {
            throw new IllegalStateException("Blocked " + action + ": environment '" + environmentName()
                    + "' is read-only (env.readOnly=true)");
        }
    }

    public static int getInt(String key, int defaultValue) {
        String value = get(key, null);
        return value == null ? defaultValue : Integer.parseInt(value);
    }

    public static double getDouble(String key, double defaultValue) {
        String value = get(key, null);
        return value == null ? defaultValue : Double.parseDouble(value);
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        String value = get(key, null);
        return value == null ? defaultValue : Boolean.parseBoolean(value);
    }

    /** Returns the active environment name (-Denv=...), or "default" when unset. */
    public static String environment() {
        return System.getProperty("env", "default");
    }

    static String toEnvName(String key) {
        return key.replace('.', '_').toUpperCase(Locale.ROOT);
    }

    private static Properties loadEnvironmentFile() {
        String env = System.getProperty("env");
        if (isBlank(env)) {
            return new Properties();
        }
        Properties props = load("environments/" + env + ".properties");
        if (props.isEmpty()) {
            throw new IllegalStateException("No environment file for '" + env
                    + "'. Expected environments/" + env + ".properties (dev, uat, prod, ...)");
        }
        return props;
    }

    private static Properties load(String resource) {
        Properties props = new Properties();
        try (InputStream in = FrameworkConfig.class.getClassLoader().getResourceAsStream(resource)) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + resource, e);
        }
        return props;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
