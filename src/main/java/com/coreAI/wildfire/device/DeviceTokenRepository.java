package com.coreAI.wildfire.device;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    /**
     * Upsert: token yoksa ekle; varsa sahibini bu kullanıcı yap ve last_seen_at'i güncelle.
     * Tek SQL olduğu için atomik: aynı token'la aynı anda iki istek gelse de UNIQUE hatası olmaz.
     * (JPQL'de ON CONFLICT yok, bu yüzden nativeQuery = PostgreSQL'in kendi SQL'i.)
     * Kullanıcı bulunamazsa (SELECT boş) hiçbir şey eklenmez → 0 döner.
     */
    @Modifying
    @Query(value = """
            INSERT INTO device_tokens (user_id, token)
            SELECT u.id, :token FROM users u WHERE u.username = :username
            ON CONFLICT (token) DO UPDATE
                SET user_id = EXCLUDED.user_id,
                    last_seen_at = now()
            """, nativeQuery = true)
    int upsert(@Param("username") String username, @Param("token") String token);

    /** Bildirim alıcıları: hesabı açık (enabled) bütün kullanıcıların bütün cihazları (11. adım kararı: herkes). */
    @Query("SELECT d.token FROM DeviceToken d WHERE d.user.enabled = true")
    List<String> findAllActiveTokens();

    /** FCM'in "geçersiz" dediği token'ları sil (11.3). */
    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.token IN :tokens")
    int deleteByTokenIn(@Param("tokens") Collection<String> tokens);

    /** Sadece KENDİ token'ını silebilir: başkasının token'ını bilen biri onun bildirimlerini kapatamasın. */
    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.token = :token AND d.user.username = :username")
    int deleteByTokenAndUsername(@Param("token") String token, @Param("username") String username);
}
