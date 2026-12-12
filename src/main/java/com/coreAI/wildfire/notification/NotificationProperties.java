package com.coreAI.wildfire.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * application.properties içindeki "notification." ayarları.
 * cameraCooldown: aynı kameradan iki bildirim arasındaki en kısa süre (yağmur koruması).
 * ttl: telefon kapalı/çevrim dışıysa FCM bildirimi en fazla ne kadar bekletsin (sonra atar).
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
        Duration cameraCooldown,
        Duration ttl
) {
}
