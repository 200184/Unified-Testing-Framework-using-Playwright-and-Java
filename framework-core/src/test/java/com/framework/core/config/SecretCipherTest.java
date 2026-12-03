package com.framework.core.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretCipherTest {

    private static final String KEY = "correct-horse-battery-staple";

    @AfterEach
    void clearProperties() {
        System.clearProperty("framework.masterKey");
        System.clearProperty("test.secret");
    }

    @Test
    void roundTripRestoresPlaintext() {
        String encrypted = SecretCipher.encrypt("s3cret!", KEY);
        assertTrue(SecretCipher.isEncrypted(encrypted));
        assertEquals("s3cret!", SecretCipher.decrypt(encrypted, KEY));
    }

    @Test
    void sameInputGivesDifferentCiphertext() {
        assertNotEquals(SecretCipher.encrypt("pw", KEY), SecretCipher.encrypt("pw", KEY));
    }

    @Test
    void wrongMasterKeyIsRejected() {
        String encrypted = SecretCipher.encrypt("pw", KEY);
        assertThrows(IllegalStateException.class, () -> SecretCipher.decrypt(encrypted, "wrong-key"));
    }

    @Test
    void alteredCiphertextIsRejected() {
        String encrypted = SecretCipher.encrypt("pw", KEY);
        String body = encrypted.substring(4, encrypted.length() - 1);
        char last = body.charAt(body.length() - 2);
        char flipped = last == 'A' ? 'B' : 'A';
        String tampered = "ENC(" + body.substring(0, body.length() - 2) + flipped + body.substring(body.length() - 1) + ")";
        assertThrows(IllegalStateException.class, () -> SecretCipher.decrypt(tampered, KEY));
    }

    @Test
    void plainValuesAreNotEncrypted() {
        assertFalse(SecretCipher.isEncrypted("secret"));
        assertThrows(IllegalArgumentException.class, () -> SecretCipher.decrypt("secret", KEY));
    }

    @Test
    void frameworkConfigDecryptsWhenMasterKeyIsSet() {
        System.setProperty("framework.masterKey", KEY);
        System.setProperty("test.secret", SecretCipher.encrypt("hidden-value", KEY));
        assertEquals("hidden-value", FrameworkConfig.get("test.secret"));
    }

    @Test
    void frameworkConfigFailsClearlyWithoutMasterKey() {
        // Only meaningful when no master key is set anywhere on this machine.
        Assumptions.assumeTrue(System.getenv(SecretCipher.MASTER_KEY_ENV) == null);
        System.setProperty("test.secret", SecretCipher.encrypt("hidden-value", KEY));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> FrameworkConfig.get("test.secret"));
        assertTrue(ex.getMessage().contains(SecretCipher.MASTER_KEY_ENV));
    }
}
