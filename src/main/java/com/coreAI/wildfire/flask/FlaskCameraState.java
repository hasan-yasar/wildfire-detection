package com.coreAI.wildfire.flask;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Ferit'in get_state_dict() çıktısındaki bir kamera.
 * Python snake_case kullanır, Java camelCase; @JsonProperty ikisini eşleştirir.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FlaskCameraState(
        @JsonProperty("cam_id") int camId,
        boolean alarm,
        double confidence,
        @JsonProperty("fire_detected") boolean fireDetected,
        @JsonProperty("smoke_detected") boolean smokeDetected,
        @JsonProperty("persistence_hits") Integer persistenceHits,
        @JsonProperty("window_size") Integer windowSize,
        @JsonProperty("growth_ratio") Double growthRatio,
        @JsonProperty("time_to_detection_sec") Double timeToDetectionSec,
        @JsonProperty("updated_at") String updatedAt,
        @JsonProperty("snapshot_url") String snapshotUrl
) {
}