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
  ile okunuyor. `FIREBASE_CREDENTIALS_PATH` da burada: Firebase servis hesabı anahtarının yolu
  (`~/.wildfire/firebase-service-account.json`, chmod 600, **iki deponun da dışında**; içeriği JWT_SECRET kadar gizli,
  asla yazdırılmaz/commit'lenmez). `.env`'e yazılan `security.jwt.access-token-ttl=1m` gibi bir satır application.properties'i ezer (test için).
- **Değerleri asla ekrana yazdırma / tekrarlama.** Görmek için: `sed 's/=.*/=***/' .env`.
  curl testinde: `set -a && source .env; set +a` ile kabuk değişkenine al, sonra `$ADMIN_PASSWORD` kullan (echo yok).
- Commit'e girmemesi gerekenler: `.env`, `data/`, `.DS_Store`. `git add -A` yerine dosyaları tek tek ekle.

## Ortam

- Spring Boot **4.1.3** (Spring Framework 7, Spring Security 7.1, Hibernate 7, **Jackson 3 = `tools.jackson` paketi**),
  Java 21 hedefli (IntelliJ JDK 25 ile çalıştırıyor), Maven, paket `com.coreAI.wildfire`.
- PostgreSQL 17, Docker container `wildfire-postgres`, port **5433** (sadece 127.0.0.1). DB ve kullanıcı: `wildfire`.
  - Başlat: `docker compose up -d` · Sorgu: `docker exec wildfire-postgres psql -U wildfire -d wildfire -c "..."`
  - Veritabanı saatleri UTC (Mac UTC+3).
- **Gerçek Flask (varsayılan, 14. adım):** `https://fertbult-wildfire-service.hf.space` (Hugging Face Space; `/api/status`,
  `/api/snapshot/{id}`, `/video_feed/{id}`). Ayrıntı: "Gerçek model" bölümü.
- Mock Flask: `cd tools && python3 mock_flask.py` (port 5050). Mock'a geçmek için `.env`'e `flask.base-url=http://localhost:5050`
  ve `flask.time-zone=Europe/Istanbul` ekle, bitince sil.
  Alarmda kalan kamerayı sustur: `curl -X POST localhost:5050/mock/clear/1`. Log'lar saatli (milisaniye); yayın açılış/kapanışı
  `[MOCK] Stream camera N opened/closed (active: n)`. `/video_feed/<id>` MJPEG 10 fps; kareler `tools/mock_frames/cam<id>/*.jpg`
  (gitignore'da, 29 MB; Ferit'in 2×2 panel kaydından `tools/extract_mock_frames.swift` ile kesildi), yoksa gömülü tek JPEG.
- Telefon backend'e **`http://localhost:8080`** ile bağlanır (adb reverse; ayrıntı mobil CLAUDE.md "Ortam"):
  `~/Downloads/wildfire-mobile/tools/adb_reverse.sh --watch` bir terminalde açık kalsın. adb yolu `~/Library/Android/sdk/platform-tools/adb`.

## Mimari

- **Paketleme özelliğe göre:** `alert/`, `auth/`, `camera/`, `common/` (+`common/error/`), `device/`, `flask/`, `image/`, `invite/`, `notification/`, `security/`, `stream/`, `user/`.
- **Akış:** `FlaskPoller` (`@Scheduled`, 1 sn) → `/api/status` → sadece **yükselen kenarda** (`alarm` false→true)
  `AlertService` kayıt açar (event_id UNIQUE = idempotency) → fotoğraf işlem **dışında** indirilir (`ImageStorageService`,
  `./data/images`, UUID ad, JPEG magic number, 5 MB).
- **Okuma/yazma ayrı servis:** `AlertService` (poller yazar), `AlertQueryService` (uygulama okur), `AlertStatusService` (operatör durumu değiştirir), `AlertDeletionService` (admin siler).
- Entity servisten dışarı çıkmaz; controller'a DTO (record) gider (`AlertResponse`: `eventId`/`imageFile` yok, `hasImage` var).
- Flyway şemayı yönetir, `ddl-auto=validate`. Migration'lar: V1 cameras+alerts, V2 zamansal metrikler,
  V3 users+refresh_tokens, V4 device_tokens, V5 users.first_name/last_name + invite_codes. **Yeni tablo = yeni V6…; eski migration'a dokunma.**
- Zamanlar `TIMESTAMPTZ`/`Instant` (UTC), API'de ISO-8601 `...Z`; yerel saate çeviri telefonda.

## API

| Uç nokta | Erişim | Not |
|---|---|---|
| `GET /api/ping` | herkes | sağlık kontrolü |
| `POST /api/auth/login` | herkes | `{username,password}` → `{accessToken, tokenType, expiresIn, refreshToken}` |
| `POST /api/auth/refresh` | herkes | `{refreshToken}` → yeni çift (rotasyon) |
| `POST /api/auth/logout` | herkes | `{refreshToken}` → 204, zinciri iptal eder |
| `POST /api/auth/register` | herkes | `{firstName,lastName,inviteCode,password}` → 201 `{username, role, accessToken, tokenType, expiresIn, refreshToken}` (otomatik giriş). Kullanıcı adı ad soyaddan, rol koddan |
| `GET /api/auth/me` | giriş | `{username, role, firstName, lastName}` (ad soyad eski kullanıcılarda null) |
| `GET /api/cameras` | giriş | etkin kameralar: `{id, name, liveAlarm, openAlerts}`; `liveAlarm` poller'ın bellekteki son durumu, Flask'a ulaşılamıyorsa `null`; `openAlerts` = NEW sayısı |
| `GET /api/cameras/{id}/stream` | giriş | canlı MJPEG (`multipart/x-mixed-replace; boundary=frame`, her parçada Content-Length), en fazla 5 dk; 404 / 429 / 503 |
| `GET /api/alerts?status=&page=&size=` | giriş | `PageResponse` (`items,page,size,totalElements,hasNext`), size 1–50, en yeni üstte |
| `GET /api/alerts/stats?days=&tz=` | giriş | `days` 1–90 (varsayılan 30), `tz` sadece bölge adı (`Europe/Istanbul`; `GMT+3` → 400, PostgreSQL işareti ters yorumlar). Günlük (eksik gün 0), kamera başına (etkin hepsi), durum sayıları, `falseAlarmRate` (işaretlenenler içinde), `avgDetectionSeconds`, `avgResponseSeconds` (null olabilir). `AlertStatsService` |
| `GET /api/alerts/{id}`, `/summary`, `/{id}/image` | giriş | image: JPEG, `Cache-Control` 7 gün private |
| `PATCH /api/alerts/{id}/status` | giriş | `{status}`; `handledBy` **token'dan** (`jwt.getSubject()`) |
| `DELETE /api/alerts` | ADMIN | `{ids:[…]}` (1–500) → 204; alarm + fotoğraf kalıcı silinir, olmayan id yok sayılır. NEW de silinebilir. `AlertDeletionService`: dosyalar commit'ten **sonra** silinir |
| `PUT /api/devices`, `DELETE /api/devices` | giriş | `{token}` (FCM, ≤512) → 204. PUT = upsert (token başka kullanıcıdaysa bu kullanıcıya geçer); DELETE sadece kendi token'ını siler |
| `POST /api/users`, `GET /api/users` | ADMIN | kullanıcı ekleme (201) / listeleme (ad soyad dahil) |
| `PATCH /api/users/{id}`, `DELETE /api/users/{id}` | ADMIN | `{enabled}` → aç/kapat; silme kalıcı (204). Kendine 400 |
| `POST /api/invites`, `GET /api/invites`, `DELETE /api/invites/{id}` | ADMIN | `{role}` → 201 `{id, code: "K7QM-2XPA", role, expiresAt}` (tam kod sadece burada); liste son 30 gün (`codeHint`, `status` ACTIVE/USED/EXPIRED/REVOKED); iptal 204, kullanılmışsa 409 |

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
- Kullanıcılar (15. adımdan sonra): `admin` (ADMIN), `ali` (OPERATOR), `hasan.yasar` (OPERATOR, Hasan'ın kayıtla açtığı hesap;
  telefonda pasif yapma testi için kapatıldı). Davet kodu #7 (…S5QT, OPERATOR) açık bırakıldı.
- Test sonunda veriyi geri al (örn. değiştirilen alarm durumları). Orijinal test verisi: alarmlar #3–#10;
  #4 ACKNOWLEDGED (handled_by `test`), #5 FALSE_ALARM (`test`), #10 ACKNOWLEDGED (`ali`, Hasan 13. adımda işaretledi),
  diğerleri NEW. 11. adımın test alarmları (#11–#23) ve fotoğrafları 12 Aralık'ta silindi; 12. adımın (#24–#31) ve
  13. adımın (#32) test alarmları da silindi, yeni alarmlar #33'ten başlar. Bütün test alarmları 30 Kasım–1 Aralık'ta:
  istatistiklerin 7 günlük görünümü bu yüzden boş.
- Bildirim testi: `curl -s -o /dev/null -X POST localhost:5050/mock/fire/3`, birkaç sn sonra `/mock/clear/3`. Aynı kamera
  10 sn içinde ikinci bildirimi almaz (yağmur koruması): art arda testlerde **kamerayı değiştir** (1–4).

## Durum ve yol haritası

| # | Adım | Durum |
|---|---|---|
| 1–8 | Spring + PostgreSQL + Flyway, entity'ler, mock Flask, poller, fotoğraf, uygulama API'si | ✅ |
| 9 | Flutter: bağlantı, özet kartı, filtreli/sayfalı liste, fotoğraflı detay | ✅ |
| 10 | Güvenlik: JWT + refresh, roller, Problem Details, PATCH status, brute force; mobilde giriş, token yenileme, durum butonları | ✅ (7 Aralık 2026; backend `5cefb41`, mobil `43eac71`) |
| 11 | Firebase Cloud Messaging: yeni alarmda anlık bildirim (ön plan / arka plan / kapalı), dokununca detay ekranı | ✅ (12 Aralık 2026; backend `69508c0`, mobil `f640c59`) |
| 12 | Canlı yayın (backend aktarıcı) + mobilde alt sekmeler, 2×2 canlı ızgara, çift dokunuşla yatay tam ekran | ✅ (12 Aralık 2026; backend `61eba78`, mobil `024702e`) |
| 13 | Arayüz: koyu/açık tema, Inter, iskelet/hata ekranları, gruplu alarm listesi, detay + fotoğraf görüntüleyici, giriş, ikon + CoreAI splash, kameralar altında istatistikler (`/api/alerts/stats`), tam ekranda gizlenen şerit | ✅ (12 Aralık 2026; backend `03fda1b`, mobil `7f21084`) |
| 15 | Davet koduyla kayıt + admin kullanıcı yönetimi (aç/kapat, sil, davet kodu) | ✅ (12 Aralık 2026; backend `1150686`, mobil `424aea9`) |
| 14 | Ferit'in gerçek linki (Hugging Face), uçtan uca test | ✅ (15 Aralık 2026; backend `5f621a8`, mobil `4758a71`) |

## Anlık bildirim (11. adım, tamamlandı)

- Firebase projesi `wildfire-alerts-a2092`, Android paket adı `com.coreai.wildfire`. `firebase-admin` 9.9.0
  (Firestore/Storage hariç tutuldu → bu yüzden `google-http-client-jackson2` ayrıca ekli; silinirse `NoClassDefFoundError: JacksonFactory`).
- `FirebaseCredentialsCondition`: anahtar dosyası yoksa/okunamıyorsa WARN "Push notifications are DISABLED" ve Firebase
  bean'leri oluşmaz; uygulama yine açılır, alarmlar kaydedilir. `PushNotificationService` `ObjectProvider` ile alır.
- **Akış:** `AlertService.createFromFlask` → `AlertCreatedEvent` yayınlar → `AlertNotificationListener`
  (`@Async` + `@TransactionalEventListener(AFTER_COMMIT)`; `@EnableAsync` ana sınıfta) → `PushNotificationService`.
  İşlem geri alınırsa bildirim gitmez; FCM yavaşsa/hatalıysa poller beklemez.
- **Alıcılar:** etkin (`enabled`) bütün kullanıcıların bütün cihazları (ADMIN + OPERATOR). `sendEachForMulticast`, 500'lük paketler.
- **Mesaj:** notification ("Fire detected"/"Smoke detected", "Kamera adı · confidence N%") + data (`alertId`, `cameraId`, `type`);
  Android: priority HIGH, TTL `notification.ttl=1h`, kanal `fire_alerts`, tag `camera-{id}` (aynı kameranın bildirimi öncekinin yerine geçer), renk `#D32F2F`.
- **Yağmur koruması** (`NotificationThrottle`, bellekte): kamera başına `notification.camera-cooldown=10s` (14. adıma kadar 60 sn'ydi); SMOKE'tan sonra
  gelen FIRE her zaman gider. Atlanan bildirimde alarm yine kaydedilir.
- **Geçersiz token temizliği:** `UNREGISTERED` her zaman; `INVALID_ARGUMENT` sadece mesajda "registration token" geçiyorsa
  (payload hatası bütün token'ları silmesin); hata kodu null ise silinmez.
- ⚠️ **`Locale.setDefault(Locale.ROOT)`** `main()`'in başında: Türkçe locale'de Firebase SDK `HIGH`'ı "hıgh" yapıyordu, FCM bütün mesajları reddediyordu.
- Log'a token'ın sadece ilk 8 karakteri yazılır.

## Canlı yayın (12. adım, tamamlandı)

- **Karar: backend aktarıcı (proxy)**, telefon Flask'a doğrudan bağlanmaz: Flask adresi/ağı gizli kalır, JWT ile korunur,
  kamera başına Flask'a **tek** bağlantı (Ferit'in sunucusu izleyici sayısıyla yüklenmez).
- `stream/CameraRelay`: kamera başına bir okuyucu thread (`relay-camera-N`, platform daemon) `FLASK/video_feed/{id}`'yi okur,
  `MjpegParser` (FF D8…FF D9) ile son kareyi tutar; izleyiciler `wait/notifyAll` ile en yeni kareyi alır (yavaş izleyici kare atlar,
  kimseyi bekletmez). Son izleyici çıkınca Flask bağlantısı kapanır; koparsa 1 sn'de bir yeniden dener.
  `HttpURLConnection` + okuma zaman aşımı + `disconnect()` (Spring'in `SimpleClientHttpResponse`'u kapatırken akışı sonuna kadar okuyordu).
- `stream/StreamRelayService.open`: kamera yoksa 404 → slot ayır (kullanıcı başına 8, toplam 30; aşılırsa **429** + Retry-After 5 sn) →
  ilk kare 8 sn'de gelmezse (telefonun 10 sn'lik sınırından kısa) **503** "Camera stream is unavailable". `StreamingResponseBody` yayını **5 dk**'da düzgünce bitirir
  (JWT sadece bağlanırken kontrol ediliyor; uygulama yeniden bağlanır, token o sırada tekrar doğrulanır).
- `stream/StreamAsyncConfig`: yayınlar için **ayrı** MVC async executor (maxViewers+2, kuyruk yok; varsayılan executor @Async
  bildirimlerle paylaşılıyor) + Tomcat async timeout = maxDuration + readTimeout + 30 sn. Ayarlar `camera.stream.*` (`StreamProperties`).
- ⚠️ **`HeaderWriterFilter.setShouldWriteHeadersEagerly(true)`** (`SecurityConfig`): güvenlik başlıkları yanıt commit edilirken
  yazılıyordu; yayın thread'i ilk flush'ı yaparken istek thread'i de başlık yazınca Tomcat `MimeHeaders` NPE veriyordu. Yan etki:
  fotoğraf yanıtında `Cache-Control` yanında `Pragma: no-cache`/`Expires: 0` da var (zararsız).
- Testte: `curl -N -m 3 -H "Authorization: Bearer $TOKEN" localhost:8080/api/cameras/1/stream -o /dev/null`; 5 dk sınırını
  denemek için `.env`'e geçici `camera.stream.max-duration=20s`. `MjpegParserTest` (3 test).

## Kayıt ve kullanıcı yönetimi (15. adım, tamamlandı)

- **Açık kayıt yok, davet kodu var:** ADMIN rol seçip kod üretir (`invite/`), kişi ad + soyad + kod + şifre ile kayıt olur,
  rolü koddan gelir. Kod `K7QM-2XPA` biçiminde (31 harflik alfabe, 0/O/1/I/L yok), **tek kullanımlık, 7 gün** (`invite.ttl`).
  DB'de sadece SHA-256 hash + son 4 karakter (`code_hint`); tam kod log'a da yazılmaz. Kullanıcı büyük/küçük harf, tire, boşluk fark etmez.
- `RegistrationService`: tek işlemde kod `FOR UPDATE` kilitlenir (`InviteService.lockActive`, `Propagation.MANDATORY`) → kullanıcı
  eklenir → kod `used_by` işaretlenir → oturum açılır. Hata olursa kod harcanmaz. Yanlış kod girişle **aynı IP sınırına** sayılır;
  yok/süresi dolmuş/kullanılmış/iptal hepsine aynı 400 mesajı.
- **Kullanıcı adı ad soyaddan** (`UsernameGenerator`): Türkçe harfler çevrilir (NFD + `ı` elle), boşluk/tire atılır,
  `ahmetcan.yilmaz`; çakışırsa `ali.yilmaz2`. Kayıt ekranı üretilen adı gösterir.
- **Pasif = hemen düşer** (Hasan'ın kararı): `ActiveUserCheck` her istekte (JWT converter'da) kullanıcının var ve etkin olduğunu
  kontrol eder (60 sn önbellek, aç/kapat/silmede `evict`) → değilse 401. Kapatınca bütün refresh token'ları iptal edilir.
  Token'ın `iat`'i kullanıcının `created_at`'inden eskiyse de red (silinip aynı adla yeniden kayıt olunursa eski token geçmesin).
- Admin kendini kapatamaz/silemez (400) → her zaman en az bir etkin admin kalır, ayrı "son admin" kontrolü gerekmez.
- Silme kalıcı: refresh/device token'lar `ON DELETE CASCADE`; `alerts.handled_by` ve `invite_codes.used_by` metin olarak kalır.
- `UsernameGeneratorTest` (3 test).

## Gerçek model (14. adım)

- Biçim mock ile aynı. Ölçümler (15 Aralık): `/api/status` ~0,85 sn, fotoğraf ~1,6 sn (ilk istekte 7 sn), yayın kamera 1–3 ~11 fps,
  kamera 4 ~3 fps; tespitten kayda ort. 1,6 sn (45 alarm). Bu yüzden zaman aşımları: bağlantı 5 sn, okuma 10 sn (`FlaskClient`).
- ⚠️ **Flask saati dilimsiz ve UTC+1** (`flask.time-zone=+01:00`). Ferit'in sunucusunun saati değişirse tespit saatleri kayar.
- Videolar döngüde: kamera 4 ~20 sn'de bir, 5 sn kadar süren alarm veriyor (saatte ~170 kayıt). Hasan'ın kararı: şimdilik her alarm
  kaydedilir, birleştirme yok; Ferit'ten videoları uzatması istenecek. **Spring'i sadece test ederken açık tut.**
- IP sınırlayıcı değişmedi: telefon backend'e araya proxy girmeden bağlanıyor. Backend bir sunucuya taşınırsa yeniden bak.

## Bilinen sınırlamalar

- `FlaskPoller`'ın son alarm durumu bellekte: mock'ta kamera alarmda kalırsa her yeniden başlatmada yeni alarm açılır.
- Sayfalama offset tabanlı; liste açıkken yeni alarm gelince "Load more" bir öğeyi tekrar getirebilir (mobilde id ile ayıklanıyor).
- NEW durumu süreyle değişmez (tasarım kararı: bakılmayan alarm kendiliğinden kapanmamalı).
- Bildirim yağmuru koruması bellekte: Spring yeniden başlayınca sıfırlanır (en kötü ihtimalle bir fazla bildirim).
- Bildirimler herkese gider; kamera/bölge bazlı abonelik yok (gerekirse FCM topic ya da kullanıcı-kamera tablosu).
- Yayın izleyici sınırları bellekte ve tek sunucu için; JWT süresi yayın sırasında dolarsa yayın 5 dk sınırına kadar sürer.
- Alarm durumu telefonda 5 sn'de bir soruluyor; daha kısa alarmda kırmızı çerçeve görünmeyebilir (kayıt ve bildirim etkilenmez).
