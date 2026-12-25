package com.icl.droidpostman.data;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.icl.droidpostman.domain.gateway.SecretCipher;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypts secrets using a hardware-backed (when available) AES-256-GCM key in AndroidKeyStore.
 * Ciphertext format: "enc:v1:" + Base64(12-byte IV || ciphertext+tag).
 * Legacy plaintext values pass through decrypt() untouched so existing files migrate seamlessly.
 */
public final class AndroidKeystoreCipher implements SecretCipher {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "droidpostman_secret_v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static volatile SecretKey cachedKey;

    @Override public String encrypt(String plain) {
        if (plain == null || plain.isEmpty()) return "";
        if (plain.startsWith(PREFIX)) return plain;
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buf = ByteBuffer.allocate(iv.length + encrypted.length);
            buf.put(iv);
            buf.put(encrypted);
            return PREFIX + Base64.encodeToString(buf.array(), Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot encrypt secret", e);
        }
    }

    @Override public String decrypt(String stored) {
        if (stored == null || stored.isEmpty()) return "";
        if (!stored.startsWith(PREFIX)) return stored;
        try {
            byte[] raw = Base64.decode(stored.substring(PREFIX.length()), Base64.NO_WRAP);
            if (raw.length <= IV_LEN) return "";
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                    new GCMParameterSpec(TAG_BITS, raw, 0, IV_LEN));
            byte[] plain = cipher.doFinal(raw, IV_LEN, raw.length - IV_LEN);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            cachedKey = null;
            return "";
        }
    }

    private static synchronized SecretKey getOrCreateKey() throws Exception {
        if (cachedKey != null) return cachedKey;
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        KeyStore.Entry entry = ks.getEntry(ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            cachedKey = ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            return cachedKey;
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        cachedKey = kg.generateKey();
        return cachedKey;
    }
}
