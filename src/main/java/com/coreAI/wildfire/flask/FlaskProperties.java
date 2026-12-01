package com.coreAI.wildfire.flask;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

/**
 * application.properties içindeki "flask." ile başlayan ayarlar.
 * Spring bu record'u otomatik doldurur: flask.base-url → baseUrl
 */
@ConfigurationProperties(prefix = "flask") //@ConfigurationProperties ayarları tek tek @Value ile okumak yerine hepsini bir nesneye toplar.
public record FlaskProperties(
        String baseUrl,
        long pollIntervalMs,
        ZoneId timeZone
) {
}