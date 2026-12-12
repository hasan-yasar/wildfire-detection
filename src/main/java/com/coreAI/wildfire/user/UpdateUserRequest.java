package com.coreAI.wildfire.user;

import jakarta.validation.constraints.NotNull;

/** PATCH /api/users/{id} gövdesi (sadece ADMIN): hesabı aç/kapat */
public record UpdateUserRequest(@NotNull Boolean enabled) {}
