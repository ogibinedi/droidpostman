package com.icl.droidpostman.domain.usecase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Passphrase-based AES-256-GCM encryption for portable Environment exports.
 * Format: "DPENC:v1:<base64-salt>:<base64-iv>:<base64-ciphertext+tag>".
 */
public final class PassphraseCrypto {
    public static final String PREFIX = "DPENC:v1:";
    private static final String KDF = "PBKDF2WithHmacSHA256";
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int ITERATIONS = 100_000;
    private static final int SALT_LEN = 16;
    private static final int IV_LEN = 12;
    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;

    private PassphraseCrypto() {}

    public static boolean isEncrypted(String text) {
        return text != null && text.trim().startsWith(PREFIX);
    }

    public static String encrypt(String plaintext, String passphrase) throws IOException {
        if (passphrase == null || passphrase.isEmpty()) {
            throw new IOException("Passphrase cannot be empty");
        }
        try {
            SecureRandom rng = new SecureRandom();
            byte[] salt = new byte[SALT_LEN];
            byte[] iv = new byte[IV_LEN];
            rng.nextBytes(salt);
            rng.nextBytes(iv);

            SecretKeySpec key = deriveKey(passphrase, salt);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal((plaintext == null ? "" : plaintext).getBytes(StandardCharsets.UTF_8));

            Base64.Encoder enc = Base64.getEncoder();
            return PREFIX + enc.encodeToString(salt) + ":" + enc.encodeToString(iv) + ":" + enc.encodeToString(encrypted);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Encryption failed: " + e.getMessage(), e);
        }
    }

    public static String decrypt(String payload, String passphrase) throws IOException {
        if (!isEncrypted(payload)) throw new IOException("Not an encrypted DroidPostman payload");
        if (passphrase == null || passphrase.isEmpty()) throw new IOException("Passphrase cannot be empty");
        String body = payload.trim().substring(PREFIX.length());
        String[] parts = body.split(":", -1);
        if (parts.length != 3) throw new IOException("Malformed encrypted payload");
        try {
            Base64.Decoder dec = Base64.getDecoder();
            byte[] salt = dec.decode(parts[0]);
            byte[] iv = dec.decode(parts[1]);
            byte[] data = dec.decode(parts[2]);

            SecretKeySpec key = deriveKey(passphrase, salt);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IOException("Wrong passphrase or corrupted encrypted file", e);
        }
    }

    private static SecretKeySpec deriveKey(String passphrase, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            byte[] bytes = SecretKeyFactory.getInstance(KDF).generateSecret(spec).getEncoded();
            return new SecretKeySpec(bytes, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
