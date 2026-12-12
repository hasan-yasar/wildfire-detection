package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.user.Role;
import jakarta.validation.constraints.NotNull;

/** POST /api/invites gövdesi: kodla kayıt olacak kişinin rolü */
public record CreateInviteRequest(@NotNull Role role) {}
