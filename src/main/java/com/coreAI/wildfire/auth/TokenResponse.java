package com.coreAI.wildfire.auth;

/**
 * Giriş ve yenileme cevabı. OAuth2'deki yaygın adlandırma: tokenType her zaman "Bearer",
 * expiresIn access token'ın kaç saniye geçerli olduğu (mobil uygulama süresi dolmadan yenileyebilsin).
 * refreshToken her yenilemede DEĞİŞİR: mobil uygulama eskisini atıp yenisini saklamalı.
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken) {

    public static TokenResponse bearer(String accessToken, long expiresIn, String refreshToken) {
        return new TokenResponse(accessToken, "Bearer", expiresIn, refreshToken);
    }

    // Token'lar bir hata logunda görünmesin
    @Override
    public String toString() {
        return "TokenResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + ", tokens=***]";
    }
}
