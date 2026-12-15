package com.coreAI.wildfire.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/auth/change-password gövdesi (16. adım). Kullanıcı adı yok: token'dan alınır. */
public record ChangePasswordRequest(
        @NotBlank @Size(max = 72) String currentPassword,
        @NotBlank @Size(min = 12, max = 72) String newPassword
) {
    @Override
    public String toString() { // şifreler log'a düşmesin
        return "ChangePasswordRequest[currentPassword=***, newPassword=***]";
    }
}
