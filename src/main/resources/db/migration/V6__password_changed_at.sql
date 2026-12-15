-- 16. adım: şifre değiştirme. Bu andan önce üretilmiş access token'lar (JWT) reddedilir (ActiveUserCheck):
-- şifre değişince diğer cihazlar 15 dk beklemeden düşer. Hiç değiştirmemiş kullanıcıda boş.
ALTER TABLE users
    ADD COLUMN password_changed_at TIMESTAMPTZ;
