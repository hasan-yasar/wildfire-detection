package com.coreAI.wildfire.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** POST /api/auth/register gövdesi (15. adım). Kullanıcı adı yok: ad soyaddan üretilir; rol davet kodundan gelir. */
public record RegisterRequest(
        // Harf (Türkçe dahil), boşluk, tire, kesme işareti; harfle başlamalı
        @NotBlank @Size(max = 50) @Pattern(regexp = "^\\p{L}[\\p{L} '-]*$", message = "must contain only letters")
        String firstName,
        @NotBlank @Size(max = 50) @Pattern(regexp = "^\\p{L}[\\p{L} '-]*$", message = "must contain only letters")
        String lastName,
        @NotBlank @Size(max = 20) String inviteCode,
        @NotBlank @Size(min = 12, max = 72) String password
) {
    @Override
    public String toString() { // şifre ve kod log'a düşmesin
        return "RegisterRequest[firstName=" + firstName + ", lastName=" + lastName + ", inviteCode=***, password=***]";
    }
}
