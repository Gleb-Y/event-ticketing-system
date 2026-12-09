package com.eventticketing.common.security;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

public final class JwtSecretKey {

    private static final int MINIMUM_KEY_LENGTH_BYTES = 32;

    private JwtSecretKey() {
    }

    public static SecretKey from(String secret) {
        byte[] key = Objects.requireNonNull(secret, "JWT secret must not be null")
                .getBytes(StandardCharsets.UTF_8);
        if (key.length < MINIMUM_KEY_LENGTH_BYTES) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 UTF-8 bytes");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }
}
