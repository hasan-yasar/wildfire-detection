package com.coreAI.wildfire.device;

import com.coreAI.wildfire.user.User;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * "device_tokens" tablosunun Java karşılığı: bir telefondaki uygulamanın FCM adresi.
 * Kayıt/güncelleme native upsert sorgusuyla yapılıyor (DeviceTokenRepository.upsert);
 * bu sınıf okumak ve 11.3'te geçersiz token'ları silmek için.
 */
@Entity
@Table(name = "device_tokens")
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 512)
    private String token;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false, insertable = false, updatable = false)
    private Instant lastSeenAt;

    protected DeviceToken() {
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getToken() { return token; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
}
