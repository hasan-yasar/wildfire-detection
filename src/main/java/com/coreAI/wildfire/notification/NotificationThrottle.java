package com.coreAI.wildfire.notification;

import com.coreAI.wildfire.alert.AlertType;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bildirim yağmuru koruması: aynı kameradan cameraCooldown (notification.camera-cooldown) içinde en fazla bir bildirim.
 * Alarm yine kaydedilir; sadece telefona tekrar bildirim gitmez.
 * İstisna: önceki bildirim SMOKE, yeni alarm FIRE ise her zaman gönderilir (durum ağırlaştı).
 * Bellekte tutulur; Spring yeniden başlayınca sıfırlanır (LoginRateLimiter gibi, sorun değil).
 */
@Component
public class NotificationThrottle {

    private record LastSent(Instant at, AlertType type) {}

    private final Duration cooldown;
    private final Map<Integer, LastSent> lastSentByCamera = new ConcurrentHashMap<>();

    public NotificationThrottle(NotificationProperties properties) {
        this.cooldown = properties.cameraCooldown();
    }

    /** Bildirim gönderilebilirse true döner ve bu anı kaydeder; gönderilmemeliyse false. */
    public boolean tryAcquire(int cameraId, AlertType type, Instant now) {
        AtomicBoolean allowed = new AtomicBoolean(false);
        // compute: "bak + karar ver + yaz" tek atomik adım. İki thread aynı anda gelse bile
        // ikisi birden "süre doldu" deyip çift bildirim gönderemez (aynı anahtar için sırayla çalışır).
        lastSentByCamera.compute(cameraId, (id, previous) -> {
            boolean cooldownOver = previous == null || !now.isBefore(previous.at().plus(cooldown));
            boolean escalated = previous != null && previous.type() == AlertType.SMOKE && type == AlertType.FIRE;
            if (cooldownOver || escalated) {
                allowed.set(true);
                return new LastSent(now, type);
            }
            return previous; // değiştirme: süre, ilk bildirimden itibaren sayılmaya devam etsin
        });
        return allowed.get();
    }
}
