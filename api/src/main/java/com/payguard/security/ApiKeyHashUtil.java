package com.payguard.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class ApiKeyHashUtil {

    private static final SecureRandom RANDOM = new SecureRandom();

    private ApiKeyHashUtil() {
    }

    public static String generateRawKey() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "pg_live_" + HexFormat.of().formatHex(bytes);
    }

    public static String prefixOf(String rawKey) {
        return rawKey.length() <= 14 ? rawKey : rawKey.substring(0, 14);
    }

    public static String sha256Hex(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawKey.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
