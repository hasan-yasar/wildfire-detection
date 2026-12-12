-- FCM cihaz token'ları (11. adım): yeni alarmda bildirim bu adreslere gönderilir.
-- Bir token = bir telefondaki uygulama. Bir kullanıcının birden çok cihazı olabilir.
-- Telefon her açılışta token'ını tekrar gönderir (upsert); çıkışta siler.
-- FCM "bu token artık geçersiz" derse gönderim sırasında silinir (11.3).
CREATE TABLE device_tokens (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Kullanıcı silinirse cihazları da silinsin
    user_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- FCM token'ları ~160 karakter; uzunluk garanti edilmediği için pay bırakıyoruz.
    -- UNIQUE: aynı telefon iki satırda olamaz (başka kullanıcı girerse satır ona taşınır)
    token         VARCHAR(512) NOT NULL UNIQUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Telefonun token'ı en son ne zaman bildirdiği (uzun süre görünmeyen cihazları temizlemek için)
    last_seen_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_device_tokens_user_id ON device_tokens (user_id);
