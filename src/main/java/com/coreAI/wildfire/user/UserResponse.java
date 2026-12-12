package com.coreAI.wildfire.user;

import java.time.Instant;

/** Kullanıcının dışarıya açık hali: şifre hash'i, deneme sayısı gibi alanlar YOK. */
public record UserResponse(Long id, String username, String firstName, String lastName, Role role,
                           boolean enabled, Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getFirstName(), u.getLastName(), u.getRole(),
                u.isEnabled(), u.getCreatedAt());
    }
}
