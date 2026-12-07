package com.coreAI.wildfire.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/auth/refresh ve /api/auth/logout gövdesi */
public record RefreshRequest(
        @NotBlank @Size(max = 100) String refreshToken   // bizim ürettiklerimiz 43 karakter
) {
    @Override
    public String toString() {
        return "RefreshRequest[refreshToken=***]";
    }
}
