package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.user.Role;

import java.time.Instant;

/** Admin listesindeki bir kod: tam kod yok, sadece son 4 karakteri ("…2XPA"). */
public record InviteResponse(Long id, String codeHint, Role role, InviteStatus status, String createdBy,
                             Instant createdAt, Instant expiresAt, String usedBy, Instant usedAt) {

    static InviteResponse from(InviteCode i, Instant now) {
        return new InviteResponse(i.getId(), i.getCodeHint(), i.getRole(), i.status(now), i.getCreatedBy(),
                i.getCreatedAt(), i.getExpiresAt(), i.getUsedBy(), i.getUsedAt());
    }
}
