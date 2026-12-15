package com.coreAI.wildfire.auth;

import java.time.Instant;

/** Admin kod üretince dönen cevap. Tam kod SADECE burada görünür; veritabanında yalnızca hash'i var. */
public record ResetCodeResponse(String username, String code, Instant expiresAt) {
}
