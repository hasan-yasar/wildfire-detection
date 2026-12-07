# Early Wildfire Smoke and Flame Detection — Backend (Spring Boot)

Bitirme projesi. Hasan Yaşar'ın kısmı: **Spring Boot backend + Flutter mobil uygulama + anlık bildirim.**
Ferit'in YOLO modeli (Flask) kameralarda duman/alev tespit ediyor; bu backend onu her saniye yokluyor, alarmları
kaydediyor ve mobil uygulamaya API sunuyor.

- Backend: bu klasör (`~/Downloads/wildfire-detection`), repo `hasan-yasar/wildfire-detection` (private)
- Mobil: `~/Downloads/wildfire-mobile`, repo `hasan-yasar/wildfire-mobile`. **Mobil tarafta çalışmadan önce
  `~/Downloads/wildfire-mobile/CLAUDE.md` dosyasını oku.**
- Ayrıntılı tarihçe, Ferit'in API'si, ortam kurulumu, yaşanan sorunlar: `~/Downloads/PROJECT_CONTEXT (3).md`
  (bölüm 0 = çalışma kuralları, 3 = Flask API, 4 = ortam, 6 = kararlar, 11 = sorunlar/dersler).
  Not: o dokümandaki kod kopyaları 9. adım sonrasına aittir; **güncel kod her zaman repodadır.**

## Hasan'la çalışma kuralları (en önemli bölüm)

- **Adım adım.** Hasan öğrenmek istiyor; bütün özelliği bir anda yazma. Büyük adımı alt adımlara böl (10.1, 10.2…),
  başta tablo halinde göster. Her alt adımda: önce kavramı ve **nedenini** anlat → karar gerekiyorsa
  **seçenekler + önerin**, kararı Hasan verir (AskUserQuestion iyi çalışıyor) → kodu yaz → değişen önemli satırları açıkla.
- **Test sonucunu önceden tahmin et** ("409 bekliyorum, çünkü…"). **Çalışmadan sonraki adıma geçme.**
- Hasan Claude Code'a yeni. Dosyaları Claude doğrudan düzenler; Hasan Spring'i IntelliJ'de çalıştırır (⌃R çalıştır,
  ⌘F2 durdur, ⌘4 log), uygulamayı Android Studio'dan telefona yükler ve sonucu bildirir. Backend'i curl ile Claude test eder.
- **Dil:** kod, log, hata mesajı, arayüz metni **İngilizce**; kod yorumları ve bütün açıklamalar **Türkçe**.
- **macOS / zsh:** komutların içine `#` yorumu koyma (zsh argüman sayıyor); yer tutucu için `< >` kullanma
  (`YENİ_IP` gibi yaz); `?`/`&` içeren URL'leri tırnakla; `git --no-pager diff`.
- **Git:** `main` dalında çalışılıyor (feature branch yok). Commit'i alt adım test edilip onaylanınca yap;
  **push'u sor** (Hasan her seferinde "Commit + push" diyor). Commit mesajı İngilizce.
- Uzun sohbet yerine her büyük adımda yeni oturum açılıyor; adım bitince bu dosyadaki "Durum" bölümünü güncelle.

## Gizli bilgiler (kesin kurallar)

- `.env` (gitignore'da, **asla commit'lenmez**): `DB_PASSWORD`, `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `JWT_SECRET`,
  `TEST_OPERATOR_USERNAME` (= `ali`), `TEST_OPERATOR_PASSWORD`. `spring.config.import=optional:file:.env[.properties]`
  ile okunuyor; `.env`'e yazılan `security.jwt.access-token-ttl=1m` gibi bir satır application.properties'i ezer (test için).
- **Değerleri asla ekrana yazdırma / tekrarlama.** Görmek için: `sed 's/=.*/=***/' .env`.
  curl testinde: `set -a && source .env; set +a` ile kabuk değişkenine al, sonra `$ADMIN_PASSWORD` kullan (echo yok).
- Commit'e girmemesi gerekenler: `.env`, `data/`, `.DS_Store`. `git add -A` yerine dosyaları tek tek ekle.

## Ortam

- Spring Boot **4.1.3** (Spring Framework 7, Spring Security 7.1, Hibernate 7, **Jackson 3 = `tools.jackson` paketi**),
  Java 21 hedefli (IntelliJ JDK 25 ile çalıştırıyor), Maven, paket `com.coreAI.wildfire`.
- PostgreSQL 17, Docker container `wildfire-postgres`, port **5433** (sadece 127.0.0.1). DB ve kullanıcı: `wildfire`.
  - Başlat: `docker compose up -d` · Sorgu: `docker exec wildfire-postgres psql -U wildfire -d wildfire -c "..."`
  - Veritabanı saatleri UTC (Mac UTC+3).
- Mock Flask: `cd tools && python3 mock_flask.py` (port 5050). Ferit'in gerçek linki gelince sadece `flask.base-url` değişir.
  Alarmda kalan kamerayı sustur: `curl -X POST localhost:5050/mock/clear/1`
- Telefon ağdan bağlanıyor: Mac IP'si değişebilir (`ipconfig getifaddr en0`); uygulamada sunucu adresi ayarlanabilir.

## Mimari

- **Paketleme özelliğe göre:** `alert/`, `auth/`, `camera/`, `common/` (+`common/error/`), `flask/`, `image/`, `security/`, `user/`.
- **Akış:** `FlaskPoller` (`@Scheduled`, 1 sn) → `/api/status` → sadece **yükselen kenarda** (`alarm` false→true)
  `AlertService` kayıt açar (event_id UNIQUE = idempotency) → fotoğraf işlem **dışında** indirilir (`ImageStorageService`,
  `./data/images`, UUID ad, JPEG magic number, 5 MB).
- **Okuma/yazma ayrı servis:** `AlertService` (poller yazar), `AlertQueryService` (uygulama okur), `AlertStatusService` (operatör durumu değiştirir).
- Entity servisten dışarı çıkmaz; controller'a DTO (record) gider (`AlertResponse`: `eventId`/`imageFile` yok, `hasImage` var).
- Flyway şemayı yönetir, `ddl-auto=validate`. Migration'lar: V1 cameras+alerts, V2 zamansal metrikler,
  V3 users+refresh_tokens. **Yeni tablo = yeni V4…; eski migration'a dokunma.**
- Zamanlar `TIMESTAMPTZ`/`Instant` (UTC), API'de ISO-8601 `...Z`; yerel saate çeviri telefonda.

## API

| Uç nokta | Erişim | Not |
|---|---|---|
| `GET /api/ping` | herkes | sağlık kontrolü |
| `POST /api/auth/login` | herkes | `{username,password}` → `{accessToken, tokenType, expiresIn, refreshToken}` |
| `POST /api/auth/refresh` | herkes | `{refreshToken}` → yeni çift (rotasyon) |
| `POST /api/auth/logout` | herkes | `{refreshToken}` → 204, zinciri iptal eder |
| `GET /api/auth/me` | giriş | `{username, role}` |
| `GET /api/alerts?status=&page=&size=` | giriş | `PageResponse` (`items,page,size,totalElements,hasNext`), size 1–50, en yeni üstte |
| `GET /api/alerts/{id}`, `/summary`, `/{id}/image` | giriş | image: JPEG, `Cache-Control` 7 gün private |
| `PATCH /api/alerts/{id}/status` | giriş | `{status}`; `handledBy` **token'dan** (`jwt.getSubject()`) |
| `POST /api/users`, `GET /api/users` | ADMIN | kullanıcı ekleme (201) / listeleme; açık kayıt yok |

**Alarm durum kuralları** (`AlertStatusService`): NEW → ACKNOWLEDGED/FALSE_ALARM herkes; zaten işaretliyse **409**
("Alert is already acknowledged by ali"); → NEW (reopen) **sadece ADMIN** (operatöre 403). `SELECT … FOR UPDATE` ile yarış önlenir.

## Güvenlik (10. adım, tamamlandı)

- JWT: Spring `oauth2-resource-server` + Nimbus, **HS256**, `JWT_SECRET` (Base64, ≥32 byte). Claim'ler: iss=`wildfire-backend`,
  sub=username, role, jti. Access token **15 dk** (`security.jwt.access-token-ttl`). `JwtAuthenticationConverter`: role → `ROLE_`.
  ⚠️ Spring JWT'yi süresi dolduktan sonra **60 sn daha** kabul eder (clock skew): 1 dk TTL ile test ederken ~2 dk bekle.
- Refresh token: 32 rastgele byte (base64url); DB'de **SHA-256 hash** (CHAR(64)). Ömür 30 gün. Her kullanımda rotasyon;
  iptal edilmiş token tekrar gelirse **bütün zincir (family_id) iptal** (reuse detection). Çoklu cihaz serbest (cihaz başına zincir).
  Gece 03:00 süresi dolanlar silinir. `@Transactional(noRollbackFor=…)`: 401 fırlatılırken iptaller geri alınmasın.
- İlk ADMIN `.env`'den (`InitialAdminSeeder`, sadece hiç kullanıcı yokken). Şifre 12–72 byte, BCrypt.
  Kullanıcı adı küçük harfe çevrilir (`Locale.ROOT`).
- Brute force: kullanıcı başına kademeli kilit (5 hatadan sonra 1 dk, ikiye katlanarak en fazla 15 dk) + IP başına
  15 dk'da 20 hata (`LoginRateLimiter`, bellekte; Spring yeniden başlayınca sıfırlanır). Kilitliyken **429 + Retry-After**.
  IP `getRemoteAddr()`'dan; **`X-Forwarded-For`'a güvenilmez** (14. adımda proxy arkasına geçilirse yeniden düşünülecek).
  Zamanlama saldırısına karşı olmayan kullanıcıda da sahte BCrypt kontrolü yapılır.
- **Hatalar hep Problem Details (RFC 9457):** `{title, status, detail, instance}`; doğrulamada ek `errors:[{field,message}]`,
  429'da `retryAfterSeconds`. Kendi hata sınıfları `common/error/` (`ApiException` alt sınıfları: `NotFoundException`,
  `ConflictException`, `BadRequestException`, `TooManyRequestsException`); `publicDetail` istemciye, iç sebep sadece loga.
  `GlobalExceptionHandler` (`@RestControllerAdvice`) + `SecurityProblemHandlers` (401/403). Stack trace dışarı çıkmaz.
  Mesajlar hep İngilizce (`spring.web.locale=en` + fixed resolver).

## Test yöntemi

- Backend'i Claude curl ile test eder; her senaryo için beklenen HTTP kodunu önceden söyler.
- Token alma: `.env`'i kabuğa yükle, `POST /api/auth/login`, cevaptan `accessToken`'ı `python3 -I -c` ile ayıkla.
- Test sonunda veriyi geri al (örn. değiştirilen alarm durumları). Orijinal test verisi: #4 ACKNOWLEDGED (handled_by `test`),
  #5 FALSE_ALARM (`test`), diğerleri NEW.
- Kullanıcılar: `admin` (ADMIN), `ali` (OPERATOR, test için).

## Durum ve yol haritası

| # | Adım | Durum |
|---|---|---|
| 1–8 | Spring + PostgreSQL + Flyway, entity'ler, mock Flask, poller, fotoğraf, uygulama API'si | ✅ |
| 9 | Flutter: bağlantı, özet kartı, filtreli/sayfalı liste, fotoğraflı detay | ✅ |
| 10 | Güvenlik: JWT + refresh, roller, Problem Details, PATCH status, brute force; mobilde giriş, token yenileme, durum butonları | ✅ (7 Aralık 2026; backend `5cefb41`, mobil `43eac71`) |
| **11** | **Firebase Cloud Messaging: yeni alarmda anlık bildirim** | ⏳ **SIRADAKİ** |
| 12 | Canlı yayın (Ferit'in `/video_feed/{id}` MJPEG; doğrudan mı, backend proxy mi — karar verilecek) | ⏳ |
| 13 | Arayüzü profesyonelleştirme | ⏳ |
| 14 | Ferit'in gerçek linki, uçtan uca test (IP limiter'ı proxy durumuna göre gözden geçir) | ⏳ |

**11. adım için önceden konuşulanlar:** Firebase Admin SDK (servis hesabı JSON'u git'e girmez); telefon FCM token'ını
backend'e kaydeder (kullanıcıya bağlı yeni tablo, çıkışta silinir); gönderim `@TransactionalEventListener(AFTER_COMMIT)` +
`@Async` (alarm kaydı bildirim yüzünden gecikmesin/geri alınmasın); Android'de `fire_alerts` IMPORTANCE_HIGH kanalı,
yüksek öncelik + TTL; aynı kamera için bildirim yağmuru engeli; geçersiz token temizliği; Android 13+ `POST_NOTIFICATIONS`
izni; Xiaomi'de otomatik başlatma + pil "Kısıtlama yok" gerekebilir; bildirime dokununca `AlertDetailScreen(alertId)` açılır
(global `navigatorKey`). Firebase paket adı `com.coreai.wildfire`. Bunlar öneri; kararları yine Hasan verir.

## Bilinen sınırlamalar

- `FlaskPoller`'ın son alarm durumu bellekte: mock'ta kamera alarmda kalırsa her yeniden başlatmada yeni alarm açılır.
- Sayfalama offset tabanlı; liste açıkken yeni alarm gelince "Load more" bir öğeyi tekrar getirebilir (mobilde id ile ayıklanıyor).
- NEW durumu süreyle değişmez (tasarım kararı: bakılmayan alarm kendiliğinden kapanmamalı).
