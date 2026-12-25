package com.icl.droidpostman.domain.gateway;

/** Encrypts and decrypts sensitive strings (tokens, passwords, secret env vars) at rest. */
public interface SecretCipher {
    String PREFIX = "enc:v1:";

    String encrypt(String plain);

    String decrypt(String stored);
}
