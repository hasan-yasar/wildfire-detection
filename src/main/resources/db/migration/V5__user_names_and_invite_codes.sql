-- 15. adım: davet koduyla kayıt.
-- Kullanıcının adı soyadı (kayıtta zorunlu; mevcut kullanıcılarda boş kalabilir: admin, ali)
ALTER TABLE users
    ADD COLUMN first_name VARCHAR(50),
    ADD COLUMN last_name  VARCHAR(50);

-- Davet kodları: ADMIN bir rol seçip kod üretir, yeni kullanıcı bu kodla kayıt olur, rolü koddan gelir.
-- Kodun kendisi değil SHA-256 hash'i saklanır (refresh token'lar gibi): veritabanı sızsa bile kod kullanılamaz.
CREATE TABLE invite_codes (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code_hash   CHAR(64)    NOT NULL UNIQUE,
    -- Kodun son 4 karakteri: admin listede hangi kod olduğunu tanısın (tam kod bir daha gösterilmez)
    code_hint   CHAR(4)     NOT NULL,
    role        VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'OPERATOR')),
    -- Kullanıcı adları metin olarak: kullanıcı silinse de geçmiş kayıt bozulmasın (alerts.handled_by gibi)
    created_by  VARCHAR(50) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,              -- tek kullanımlık: doluysa kod bitti
    used_by     VARCHAR(50),
    revoked_at  TIMESTAMPTZ               -- admin iptal ettiyse
);

CREATE INDEX idx_invite_codes_created_at ON invite_codes (created_at DESC);
