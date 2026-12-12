package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.user.Role;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** "invite_codes" tablosu: tek kullanımlık, süreli davet kodu (15. adım). */
@Entity
@Table(name = "invite_codes")
public class InviteCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR) // sütun CHAR(64): ddl-auto=validate VARCHAR beklemesin (RefreshToken'daki gibi)
    @Column(name = "code_hash", nullable = false, unique = true, length = 64)
    private String codeHash;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "code_hint", nullable = false, length = 4)
    private String codeHint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "used_by", length = 50)
    private String usedBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected InviteCode() {
    }

    public InviteCode(String codeHash, String codeHint, Role role, String createdBy, Instant now, Instant expiresAt) {
        this.codeHash = codeHash;
        this.codeHint = codeHint;
        this.role = role;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    /** Kodun şu anki durumu (veritabanında ayrı sütun yok, alanlardan hesaplanır) */
    public InviteStatus status(Instant now) {
        if (usedAt != null) return InviteStatus.USED;
        if (revokedAt != null) return InviteStatus.REVOKED;
        if (!now.isBefore(expiresAt)) return InviteStatus.EXPIRED;
        return InviteStatus.ACTIVE;
    }

    public void markUsed(String username, Instant now) {
        this.usedBy = username;
        this.usedAt = now;
    }

    public void revoke(Instant now) {
        this.revokedAt = now;
    }

    public Long getId() { return id; }
    public String getCodeHint() { return codeHint; }
    public Role getRole() { return role; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public String getUsedBy() { return usedBy; }
}
