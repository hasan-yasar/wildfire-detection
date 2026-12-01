package com.coreAI.wildfire.flask;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** GET /api/status cevabı. Bize sadece kamera listesi lazım. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FlaskStatusResponse(List<FlaskCameraState> cameras) {
}