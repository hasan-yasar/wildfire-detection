package com.coreAI.wildfire.auth;

/**
 * Giriş cevabı. OAuth2'deki yaygın adlandırma: tokenType her zaman "Bearer",
 * expiresIn saniye cinsinden (mobil uygulama süresi dolmadan yenileyebilsin).
 * 10.3'te refreshToken alanı eklenecek.
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse bearer(String accessToken, long expiresIn) {
        return new TokenResponse(accessToken, "Bearer", expiresIn);
    }
}
