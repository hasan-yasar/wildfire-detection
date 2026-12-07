package com.coreAI.wildfire.alert;

import jakarta.validation.constraints.NotNull;

/**
 * PATCH /api/alerts/{id}/status gövdesi: {"status": "ACKNOWLEDGED"}
 * Bilinmeyen değer ("BURNING") JSON okunurken reddedilir → 400.
 */
public record AlertStatusUpdateRequest(@NotNull AlertStatus status) {
}
