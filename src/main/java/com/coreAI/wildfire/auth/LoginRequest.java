package com.coreAI.wildfire.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/auth/login gövdesi. Kurallara uymayan istek (boş alan, çok uzun değer) → 400. */
public record LoginRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(max = 72) String password   // BCrypt 72 byte'tan sonrasını zaten kullanmaz
) {
    // Şifre bir hata logunda düz metin görünmesin
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=***]";
    }
}
