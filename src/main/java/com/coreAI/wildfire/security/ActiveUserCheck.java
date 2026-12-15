package com.coreAI.wildfire.security;

import com.coreAI.wildfire.user.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Bu token'ın sahibi hâlâ etkin mi?" (15. adım, Hasan'ın kararı: pasif yapılan kullanıcı HEMEN düşsün).
 *
 * JWT kendi başına geçerli: 15 dk dolmadan iptal edilemez. Bu yüzden her istekte kullanıcının durumuna bakıyoruz.
 * Her istekte veritabanına gitmemek için sonuç 60 sn bellekte tutulur; admin bir kullanıcıyı kapatınca/silince
 * {@link #evict} ile önbellekten hemen silinir → bir sonraki istekte 401.
 */
@Component
public class ActiveUserCheck {

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private record Entry(boolean enabled, Instant tokensValidFrom, Instant loadedAt) {}

    private final UserRepository userRepository;
    private final Map<String, Entry> cache = new ConcurrentHashMap<>();

    public ActiveUserCheck(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * issuedAt: token'ın üretildiği an. Kullanıcı silinip aynı adla YENİ biri kayıt olduysa, eski kişinin token'ı
     * yeni hesaptan önce üretilmiştir → reddedilir. Şifre değişince de aynı: eski şifreyle alınmış token'lar düşer. (JWT saniye hassasiyetinde, 1 sn pay.)
     */
    public boolean isActive(String username, Instant issuedAt) {
        Instant now = Instant.now();
        Entry entry = cache.get(username);
        if (entry == null || entry.loadedAt().plus(CACHE_TTL).isBefore(now)) {
            entry = userRepository.findByUsername(username)
                    .map(u -> new Entry(u.isEnabled(),
                            u.getPasswordChangedAt() != null ? u.getPasswordChangedAt() : u.getCreatedAt(), now))
                    .orElse(new Entry(false, Instant.EPOCH, now)); // kullanıcı yok (silinmiş) = etkin değil
            cache.put(username, entry);
        }
        if (!entry.enabled()) {
            return false;
        }
        return issuedAt == null || !issuedAt.plusSeconds(1).isBefore(entry.tokensValidFrom());
    }

    /** Kullanıcı açıldı/kapandı/silindi ya da şifresi değişti: önbellekteki eski bilgiyi at */
    public void evict(String username) {
        cache.remove(username);
    }

    /**
     * İşlem içinden çağır: önbellek COMMIT'ten sonra temizlenir. Önce silinseydi araya giren bir istek eski bilgiyi
     * veritabanından okuyup 60 sn daha saklayabilirdi.
     */
    public void evictAfterCommit(String username) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                evict(username);
            }
        });
    }
}
