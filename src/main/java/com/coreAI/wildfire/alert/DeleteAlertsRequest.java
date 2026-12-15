package com.coreAI.wildfire.alert;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** DELETE /api/alerts gövdesi: {"ids": [33, 34]}. Tek alarm da bir elemanlı listeyle silinir. */
public record DeleteAlertsRequest(@NotEmpty @Size(max = 500) List<@NotNull Long> ids) {
}
