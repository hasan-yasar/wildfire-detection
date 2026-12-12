package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.user.Role;

import java.time.Instant;

/** Kod oluşturulunca dönen cevap. Tam kod SADECE burada görünür; veritabanında yalnızca hash'i var. */
public record InviteCreatedResponse(Long id, String code, Role role, Instant expiresAt) {}
