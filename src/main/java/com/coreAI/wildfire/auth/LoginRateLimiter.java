package com.coreAI.wildfire.auth;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP başına başarısız giriş sınırı: son 15 dakikada en fazla 20 yanlış deneme ("kayan pencere").
 *
 * Hesap kilidi tek bir kullanıcı adını korur; bu sınır ise aynı yerden BİRÇOK kullanıcı adını deneyen
 * saldırgana karşı (örn. admin, ali, veli... sırayla). İkisi birlikte "derinlemesine savunma".
 *
 * Bellekte tutuluyor (uygulama yeniden başlayınca sıfırlanır; hesap kilidi ise veritabanında, kalıcı).
 * Tek backend olduğu için yeterli; birden çok sunucu olsaydı Redis gibi ortak bir yer gerekirdi.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_FAILURES = 20;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    // IP → o IP'nin penceredeki başarısız denemelerinin zamanları (eskiden yeniye)
    private final Map<String, Deque<Instant>> failuresByIp = new ConcurrentHashMap<>();

    /** Sınır aşıldıysa ne kadar beklenmesi gerektiğini döner; aşılmadıysa boş. */
    public Optional<Duration> retryAfter(String ip, Instant now) {
        Deque<Instant> failures = failuresByIp.get(ip);
        if (failures == null) {
            return Optional.empty();
        }
        synchronized (failures) {
            dropOld(failures, now);
            if (failures.size() < MAX_FAILURES) {
                return Optional.empty();
            }
            // En eski deneme pencereden çıkınca bir hak açılır
            return Optional.of(Duration.between(now, failures.peekFirst().plus(WINDOW)));
        }
    }

    public void recordFailure(String ip, Instant now) {
        Deque<Instant> failures = failuresByIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (failures) {
            dropOld(failures, now);
            failures.addLast(now);
        }
    }

    /** Her 10 dakikada bir boşalan kayıtları sil (harita sonsuza kadar büyümesin). */
    @Scheduled(fixedDelay = 10 * 60 * 1000)
    public void cleanUp() {
        Instant now = Instant.now();
        failuresByIp.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                dropOld(entry.getValue(), now);
                return entry.getValue().isEmpty();
            }
        });
    }

    private static void dropOld(Deque<Instant> failures, Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!failures.isEmpty() && failures.peekFirst().isBefore(cutoff)) {
            failures.pollFirst();
        }
    }
}
