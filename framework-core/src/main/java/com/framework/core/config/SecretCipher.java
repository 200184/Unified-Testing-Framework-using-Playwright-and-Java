package com.framework.core.config;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts config values so they can live in properties files.
 *
 * Format: ENC(base64(salt | iv | ciphertext)). AES-256-GCM, key derived from the master key with
 * PBKDF2-HMAC-SHA256. The master key is never stored in the repo. It comes from the
 * FRAMEWORK_MASTER_KEY environment variable (or -Dframework.masterKey) on the machine or CI agent.
 *
 * Encrypt a value (the secret is read from stdin so it never appears in shell history):
 *   printf '%s' 'my-secret' | FRAMEWORK_MASTER_KEY=... scripts/encrypt-secret.sh
 */
public final class SecretCipher {

    public static final String MASTER_KEY_ENV = "FRAMEWORK_MASTER_KEY";
    private static final String PREFIX = "ENC(";
    private static final String SUFFIX = ")";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int ITERATIONS = 210_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretCipher() {
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX) && value.endsWith(SUFFIX);
    }

    public static String encrypt(String plaintext, String masterKey) {
        requireKey(masterKey);
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(masterKey, salt), new GCMParameterSpec(TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] all = ByteBuffer.allocate(salt.length + iv.length + ciphertext.length)
                    .put(salt).put(iv).put(ciphertext).array();
            return PREFIX + Base64.getEncoder().encodeToString(all) + SUFFIX;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    public static String decrypt(String value, String masterKey) {
        if (!isEncrypted(value)) {
            throw new IllegalArgumentException("Value is not in ENC(...) format");
        }
        requireKey(masterKey);
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(value.substring(PREFIX.length(), value.length() - SUFFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Value inside ENC(...) is not valid base64", e);
        }
        ByteBuffer buffer = ByteBuffer.wrap(decoded);
        if (buffer.remaining() <= SALT_BYTES + IV_BYTES) {
            throw new IllegalArgumentException("Encrypted value is too short to be valid");
        }
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        byte[] ciphertext = new byte[buffer.remaining() - SALT_BYTES - IV_BYTES];
        buffer.get(salt).get(iv).get(ciphertext);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(masterKey, salt), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new IllegalStateException("Cannot decrypt value: wrong master key or the value was altered", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Decryption failed", e);
        }
    }

    /**
     * The master key: -Dframework.masterKey first (same precedence as other config), then the
     * FRAMEWORK_MASTER_KEY environment variable. Null when neither is set.
     */
    public static String masterKeyFromEnvironment() {
        String key = System.getProperty("framework.masterKey");
        if (key == null || key.isBlank()) {
            key = System.getenv(MASTER_KEY_ENV);
        }
        return key == null || key.isBlank() ? null : key;
    }

    private static SecretKey deriveKey(String masterKey, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(masterKey.toCharArray(), salt, ITERATIONS, KEY_BITS);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        return new SecretKeySpec(key, "AES");
    }

    private static void requireKey(String masterKey) {
        if (masterKey == null || masterKey.isBlank()) {
            throw new IllegalStateException("Master key is not set. Export " + MASTER_KEY_ENV + " first.");
        }
    }

    /**
     * CLI: "encrypt" or "decrypt" with the input read from stdin, and the master key from the environment.
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 1 || !(args[0].equals("encrypt") || args[0].equals("decrypt"))) {
            System.err.println("Usage: SecretCipher encrypt|decrypt  (input on stdin)");
            System.exit(2);
        }
        String input = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        input = input.endsWith("\n") ? input.substring(0, input.length() - 1) : input;
        String key = masterKeyFromEnvironment();
        String output = args[0].equals("encrypt") ? encrypt(input, key) : decrypt(input.trim(), key);
        System.out.println(output);
    }
}
