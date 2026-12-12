package com.coreAI.wildfire.alert;

import java.time.Instant;

/**
 * "Yeni bir alarm kaydedildi" olayı. AlertService yayınlar; kimin dinlediğini bilmez
 * (şu an NotificationListener dinliyor, ileride e-posta/SMS de eklenebilir).
 * Entity değil, sade bir record: olay başka thread'e geçtiğinde LAZY ilişki sorunu çıkmasın.
 */
public record AlertCreatedEvent(
        long alertId,
        int cameraId,
        String cameraName,
        AlertType type,
        double confidence,
        Instant detectedAt
) {
}
