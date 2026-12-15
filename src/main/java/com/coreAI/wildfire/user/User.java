package com.coreAI.wildfire.user;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Locale;

/**
 * "users" tablosunun Java karşılığı.
 * Şifre burada hiçbir zaman düz metin olarak durmaz; sadece BCrypt hash'i tutulur.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    // Kayıtta zorunlu (15. adım); eski kullanıcılarda (admin, ali) boş
    @Column(name = "first_name", length = 50)
    private String firstName;

    @Column(name = "last_name", length = 50)
    private String lastName;

    // Java tarafı yazıyor (constructor): kayıttan hemen sonra cevapta gösterebilmek için.
    // insertable=false olsaydı değeri veritabanı koyardı ama nesnede null kalırdı.
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Şifre en son ne zaman değişti (16. adım); hiç değişmediyse null
    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    protected User() {
    }

    /** passwordHash: PasswordEncoder'dan geçmiş değer. Düz şifre buraya asla gelmemeli. */
    public User(String username, String passwordHash, Role role) {
        this(username, passwordHash, role, null, null);
    }

    /** Davet koduyla kayıt (15. adım): ad soyad da saklanır. */
    public User(String username, String passwordHash, Role role, String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.username = normalizeUsername(username);
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = true;
        this.failedAttempts = 0;
        this.createdAt = Instant.now();
    }

    /** Girişte ve kayıtta aynı kural: baştaki/sondaki boşluklar atılır, küçük harfe çevrilir. */
    public static String normalizeUsername(String username) {
        // Locale.ROOT: Türkçe ayarlı bir bilgisayarda "ADMIN" → "admın" (noktasız ı) olmasın
        return username.trim().toLowerCase(Locale.ROOT);
    }

    /** Hesap şu an kilitli mi? (Brute force koruması, 10.6) */
    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Yanlış şifre: sayacı artırır, yeni değeri döner. Kilit süresine AuthService karar verir. */
    public int recordFailedLogin() {
        return ++failedAttempts;
    }

    public void lockUntil(Instant until) {
        this.lockedUntil = until;
    }

    /** Admin hesabı açar/kapatır (15. adım). Kapalı hesap giriş yapamaz, bildirim almaz, token'ı reddedilir. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Yeni şifre (hash'lenmiş). Yanlış deneme sayacı ve kilit de sıfırlanır.
     * Bu andan önce üretilmiş access token'lar geçersiz olur (ActiveUserCheck).
     */
    public void changePassword(String newPasswordHash, Instant now) {
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = now;
        recordSuccessfulLogin();
    }

    /** Doğru şifre: sayaç ve kilit sıfırlanır. */
    public void recordSuccessfulLogin() {
        this.failedAttempts = 0;
        this.lockedUntil = null;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public int getFailedAttempts() { return failedAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPasswordChangedAt() { return passwordChangedAt; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
}
