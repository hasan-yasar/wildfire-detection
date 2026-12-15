package com.coreAI.wildfire.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/auth/reset-password gövdesi (16. adım) */
public record ResetPasswordRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(min = 12, max = 72) String newPassword
) {
    @Override
    public String toString() { // kod ve şifre log'a düşmesin
        return "ResetPasswordRequest[username=" + username + ", code=***, newPassword=***]";
    }
}
