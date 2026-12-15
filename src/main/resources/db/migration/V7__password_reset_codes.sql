-- 16. adım: "şifremi unuttum". Admin bir kullanıcı için kod üretir, kullanıcı bu kodla yeni şifre belirler.
-- Anahtar user_id: kullanıcı başına EN FAZLA bir kod. Yeni kod eskisinin yerine geçer, kullanılan kod silinir.
CREATE TABLE password_reset_codes (
    user_id    BIGINT      PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    code_hash  CHAR(64)    NOT NULL UNIQUE,   -- kodun kendisi değil SHA-256 hash'i (davet kodları gibi)
    created_by VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL
);
