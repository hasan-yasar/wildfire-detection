package com.coreAI.wildfire.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** POST /api/users gövdesi (sadece ADMIN). */
public record CreateUserRequest(
        // Harf, rakam, nokta, alt çizgi, tire; 3-50 karakter. Boşluk ve özel karakter yok.
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
                message = "must be 3-50 characters: letters, digits, '.', '_' or '-'")
        String username,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotNull Role role
) {
    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", role=" + role + ", password=***]";
    }
}
