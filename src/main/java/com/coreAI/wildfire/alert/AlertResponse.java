package com.coreAI.wildfire.alert;

import java.time.Instant;

// Mobil uygulamaya giden alarm bilgisi (entity'nin dışarıya açık yüzü)
public record AlertResponse(
        Long id,
        int cameraId,
        String cameraName,          // Uygulama ayrıca kamera sorgulamasın diye adı da ekliyoruz
        AlertType type,
        double confidence,
        Integer persistenceHits,
        Integer windowSize,
        Double growthRatio,
        Double timeToDetectionSec,
        Instant detectedAt,
        Instant receivedAt,
        AlertStatus status,
        String handledBy,
        Instant handledAt,
        boolean hasImage            // Dosya adını değil, sadece "fotoğraf var mı" bilgisini veriyoruz
) {
    // Entity → DTO dönüşümü. Kamera LAZY olduğu için açık bir işlem (transaction) içinde çağrılmalı.
    public static AlertResponse from(Alert a) {
        return new AlertResponse(
                a.getId(),
                a.getCamera().getId(),
                a.getCamera().getName(),
                a.getType(),
                a.getConfidence(),
                a.getPersistenceHits(),
                a.getWindowSize(),
                a.getGrowthRatio(),
                a.getTimeToDetectionSec(),
                a.getDetectedAt(),
                a.getReceivedAt(),
                a.getStatus(),
                a.getHandledBy(),
                a.getHandledAt(),
                a.getImageFile() != null
        );
    }
}