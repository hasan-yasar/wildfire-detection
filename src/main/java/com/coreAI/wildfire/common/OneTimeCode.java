package com.coreAI.wildfire.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Elle yazılan tek kullanımlık kodlar (davet ve şifre sıfırlama): "K7QM-2XPA".
 * 8 karakter, karışan harfler yok (0/O, 1/I/L). 31^8 ≈ 850 milyar ihtimal; denemeler IP başına sınırlı olduğu için tahmin edilemez.
 */
public final class OneTimeCode {

    public static final int LENGTH = 8;
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private OneTimeCode() {
    }

    /** Tiresiz yeni kod ("K7QM2XPA") */
    public static String random() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** "K7QM2XPA" → "K7QM-2XPA" (okuması ve söylemesi kolay) */
    public static String format(String code) {
        return code.substring(0, 4) + "-" + code.substring(4);
    }

    /** Kullanıcının yazdığı kodu karşılaştırılabilir hale getirir: büyük harf, tire/boşluk atılır ("k7qm 2xpa" → "K7QM2XPA") */
    public static String normalize(String input) {
        return input.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }

    /** Veritabanında kodun kendisi değil bu değer durur */
    public static String hash(String normalizedCode) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalizedCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e); // her JVM'de var, olmaz
        }
    }
}
