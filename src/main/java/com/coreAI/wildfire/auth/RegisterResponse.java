package com.coreAI.wildfire.auth;

/**
 * Kayıt cevabı: üretilen kullanıcı adı (ekranda gösterilir, sonraki girişlerde lazım) + giriş token'ları
 * (kullanıcı kayıttan sonra otomatik giriş yapmış olur).
 */
public record RegisterResponse(String username, String role, String accessToken, String tokenType,
                               long expiresIn, String refreshToken) {

    @Override
    public String toString() { // token'lar bir hata logunda görünmesin
        return "RegisterResponse[username=" + username + ", role=" + role + ", tokens=***]";
    }
}
