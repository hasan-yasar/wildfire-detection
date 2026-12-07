-- Kullanıcılar: mobil uygulamaya giriş yapan operatörler ve yöneticiler.
-- Açık kayıt yok; ilk ADMIN .env'den, diğerleri ADMIN tarafından eklenir.
CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Kullanıcı adları küçük harfle saklanır ("Admin" ile "admin" aynı kişi olmasın)
    username        VARCHAR(50)  NOT NULL UNIQUE
                        CHECK (username = lower(username) AND length(username) >= 3),
    -- Şifrenin kendisi değil, BCrypt hash'i ("$2a$10$..." 60 karakter)
    password_hash   VARCHAR(100) NOT NULL,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'OPERATOR')),
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Brute force koruması (10.6): üst üste yanlış şifre sayısı ve kilidin açılacağı an
    failed_attempts INTEGER      NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    locked_until    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Refresh token'lar (10.3). Token'ın kendisi değil SHA-256 hash'i saklanır:
-- veritabanı sızsa bile buradaki değerlerle giriş yapılamaz.
CREATE TABLE refresh_tokens (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  CHAR(64)    NOT NULL UNIQUE,   -- SHA-256 = 64 hex karakter
    -- Bir cihazdaki oturumun bütün token'ları aynı family_id'yi taşır (rotasyon zinciri).
    -- İptal edilmiş bir token tekrar gelirse bütün zincir iptal edilir.
    family_id   UUID        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ                    -- null = hâlâ geçerli
);

CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
