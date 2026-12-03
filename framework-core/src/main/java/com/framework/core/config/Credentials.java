package com.framework.core.config;

import com.framework.core.app.AppUnderTest;

/**
 * Login credentials for the target system. Read from config and decrypted at runtime.
 *   embedded demo app  -> demo.username / demo.password
 *   real environment   -> app.username  / app.password  (store the password as ENC(...))
 */
public record Credentials(String username, String password) {

    public static Credentials forTarget() {
        String prefix = AppUnderTest.isEmbedded() ? "demo." : "app.";
        String username = FrameworkConfig.get(prefix + "username", "");
        String password = FrameworkConfig.get(prefix + "password", "");
        if (username.isEmpty() || password.isEmpty()) {
            throw new IllegalStateException("Missing " + prefix + "username or " + prefix + "password in config");
        }
        return new Credentials(username, password);
    }

    /** Never print the password. */
    @Override
    public String toString() {
        return "Credentials[username=" + username + ", password=****]";
    }
}
