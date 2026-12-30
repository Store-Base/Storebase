package com.storebase.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Segredos opacos com 256 bits; somente SHA-256 fica guardado. */
final class TokensRastreamento {
    private static final SecureRandom RANDOM = new SecureRandom();
    private TokensRastreamento() {}

    static String novo() {
        byte[] segredo = new byte[32];
        RANDOM.nextBytes(segredo);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(segredo);
    }

    static boolean valido(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }
}
