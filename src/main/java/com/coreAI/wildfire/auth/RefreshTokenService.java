package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Refresh token'ların yaşam döngüsü: üretme, rotasyon (her kullanımda yenisi), tekrar kullanım tespiti, iptal.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final int TOKEN_BYTES = 32;                       // 256 bit rastgelelik
    private static final SecureRandom RANDOM = new SecureRandom();   // kriptografik rastgele (Random değil!)

    /** Rotasyon sonucu: token kime ait ve yerine verilen yeni token */
    public record Rotation(User user, String newToken) {}

    private final RefreshTokenRepository repository;
    private final RefreshTokenProperties props;

    public RefreshTokenService(RefreshTokenRepository repository, RefreshTokenProperties props) {
        this.repository = repository;
        this.props = props;
    }

    /** Girişte: bu cihaz için yeni bir zincir (family) başlatır. */
    @Transactional
    public String startSession(User user) {
        return issue(user, UUID.randomUUID());
    }

    /**
     * Eski token'ı iptal edip aynı zincirde yenisini verir.
     *
     * noRollbackFor: Normalde @Transactional, RuntimeException fırlayınca bütün değişiklikleri geri alır.
     * Tekrar kullanım tespit edince zinciri iptal edip SONRA 401 fırlatıyoruz; geri alma olsaydı
     * iptal de geri alınırdı ve çalınan token çalışmaya devam ederdi.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken) {
        Instant now = Instant.now();
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("unknown token"));

        if (token.isRevoked()) {
            // Bu token daha önce kullanılıp yenisiyle değiştirilmişti. Tekrar geliyorsa biri onu kopyalamış olabilir:
            // gerçek sahibi mi saldırgan mı bilemeyiz → bu cihazdaki oturumun bütün token'larını iptal et.
            int revoked = repository.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user '{}': revoked {} token(s) in session {}",
                    token.getUser().getUsername(), revoked, token.getFamilyId());
            throw new InvalidRefreshTokenException("token reuse");
        }
        if (token.isExpired(now)) {
            throw new InvalidRefreshTokenException("token expired");
        }
        User user = token.getUser();
        if (!user.isEnabled()) {
            repository.revokeFamily(token.getFamilyId(), now);
            throw new InvalidRefreshTokenException("user disabled");
        }

        token.revoke(now); // eskisi bir daha kullanılamaz (işlem bitince UPDATE olarak yazılır)
        return new Rotation(user, issue(user, token.getFamilyId()));
    }

    /** Çıkış: bu cihazdaki oturumun bütün token'larını iptal eder. Token geçersizse sessizce geçer. */
    @Transactional
    public void logout(String rawToken) {
        repository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    /** Her gece 03:00'te süresi dolmuş token'ları sil. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void deleteExpired() {
        int deleted = repository.deleteExpired(Instant.now());
        if (deleted > 0) {
            log.info("Deleted {} expired refresh token(s)", deleted);
        }
    }

    private String issue(User user, UUID familyId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        // URL'de/JSON'da sorun çıkarmayan Base64 (+ / = yok): 43 karakter
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        repository.save(new RefreshToken(user, hash(rawToken), familyId, Instant.now().plus(props.ttl())));
        return rawToken; // ham hali sadece bir kez, kullanıcıya dönerken var; veritabanında yok
    }

    /**
     * SHA-256, BCrypt değil. Neden? (1) Token 256 bit rastgele; şifreler gibi tahmin edilemez, yavaş hash'e gerek yok.
     * (2) Token'ı hash'iyle ARAMAMIZ gerekiyor; BCrypt her seferinde farklı tuz kullandığı için aranamaz.
     */
    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest); // 64 hex karakter = CHAR(64)
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e); // her JVM'de var; olmazsa olmaz
        }
    }
}
