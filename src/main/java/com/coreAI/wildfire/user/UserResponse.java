package com.coreAI.wildfire.user;

import java.time.Instant;

/** Kullanıcının dışarıya açık hali: şifre hash'i, deneme sayısı gibi alanlar YOK. */
public record UserResponse(Long id, String username, Role role, boolean enabled, Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getRole(), u.isEnabled(), u.getCreatedAt());
    }
}
