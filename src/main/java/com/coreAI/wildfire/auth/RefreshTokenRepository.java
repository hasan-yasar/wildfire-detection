package com.coreAI.wildfire.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // PESSIMISTIC_WRITE → SQL'de "SELECT ... FOR UPDATE": aynı token'la aynı anda iki istek gelirse
    // ikincisi, birincinin işlemi bitene kadar bekler. Böylece bir token iki kez "yenilenemez".
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // Bir cihazdaki oturumun (zincirin) hâlâ geçerli bütün token'larını iptal et — tek UPDATE sorgusu
    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    // Hesap kapatılınca: kullanıcının BÜTÜN cihazlarındaki oturumları iptal et (15. adım)
    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.user.id = :userId AND t.revokedAt IS NULL")
    int revokeAllForUser(@Param("userId") long userId, @Param("now") Instant now);

    // Süresi dolmuş token'ları sil (tablo sonsuza kadar büyümesin)
    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
