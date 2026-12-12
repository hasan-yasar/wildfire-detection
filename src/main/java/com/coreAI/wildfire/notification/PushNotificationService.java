package com.coreAI.wildfire.notification;

import com.coreAI.wildfire.alert.AlertCreatedEvent;
import com.coreAI.wildfire.alert.AlertType;
import com.coreAI.wildfire.device.DeviceTokenService;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Yeni alarm bildirimini FCM üzerinden giriş yapmış bütün cihazlara gönderir.
 * Mesaj türü: notification + data (11. adım kararı). Uygulama kapalıyken Android bildirimi kendisi gösterir;
 * data içindeki alertId, dokununca doğru detay ekranını açmak için.
 */
@Service
public class PushNotificationService {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationService.class);

    /** FCM tek çağrıda en fazla 500 token kabul ediyor. */
    private static final int MAX_TOKENS_PER_CALL = 500;
    /** Telefondaki bildirim kanalı (11.5'te uygulamada oluşturulacak; yoksa Android varsayılan kanalı kullanır). */
    static final String ANDROID_CHANNEL_ID = "fire_alerts";

    // ObjectProvider: Firebase kapalıysa (anahtar dosyası yok) FirebaseMessaging bean'i hiç yok.
    // Doğrudan enjekte etseydik uygulama açılmazdı; böylece "varsa kullan" diyebiliyoruz.
    private final ObjectProvider<FirebaseMessaging> firebaseMessaging;
    private final DeviceTokenService deviceTokenService;
    private final NotificationThrottle throttle;
    private final NotificationProperties properties;

    public PushNotificationService(ObjectProvider<FirebaseMessaging> firebaseMessaging,
                                   DeviceTokenService deviceTokenService,
                                   NotificationThrottle throttle,
                                   NotificationProperties properties) {
        this.firebaseMessaging = firebaseMessaging;
        this.deviceTokenService = deviceTokenService;
        this.throttle = throttle;
        this.properties = properties;
    }

    public void sendNewAlert(AlertCreatedEvent event) {
        FirebaseMessaging fcm = firebaseMessaging.getIfAvailable();
        if (fcm == null) {
            log.debug("Push notifications disabled; alert #{} not sent", event.alertId());
            return;
        }
        if (!throttle.tryAcquire(event.cameraId(), event.type(), Instant.now())) {
            log.info("Notification for alert #{} skipped: camera {} was notified less than {} ago",
                    event.alertId(), event.cameraId(), properties.cameraCooldown());
            return;
        }

        List<String> tokens = deviceTokenService.findRecipientTokens();
        if (tokens.isEmpty()) {
            log.info("Notification for alert #{} not sent: no registered devices", event.alertId());
            return;
        }

        int success = 0;
        List<String> invalid = new ArrayList<>();
        try {
            // 500'lük gruplar halinde gönder (şu an birkaç cihaz var ama sınırı baştan doğru ele alalım)
            for (int from = 0; from < tokens.size(); from += MAX_TOKENS_PER_CALL) {
                List<String> batch = tokens.subList(from, Math.min(from + MAX_TOKENS_PER_CALL, tokens.size()));
                BatchResponse response = fcm.sendEachForMulticast(buildMessage(event, batch));
                success += response.getSuccessCount();

                // Cevaplar token listesiyle AYNI SIRADA gelir: i. cevap = i. token
                List<SendResponse> responses = response.getResponses();
                for (int i = 0; i < responses.size(); i++) {
                    SendResponse r = responses.get(i);
                    if (r.isSuccessful()) {
                        continue;
                    }
                    FirebaseMessagingException error = r.getException();
                    log.warn("FCM rejected token {}…: {} ({})", preview(batch.get(i)),
                            error.getMessagingErrorCode(), error.getMessage());
                    if (isInvalidToken(error)) {
                        invalid.add(batch.get(i));
                    }
                }
            }
        } catch (FirebaseMessagingException e) {
            // Bütün çağrı başarısız (ağ yok, anahtar geçersiz vb.). Alarm zaten kayıtlı; sadece bildirim gitmedi.
            log.error("FCM send failed for alert #{}: {} {}", event.alertId(), e.getMessagingErrorCode(), e.getMessage());
            return;
        }

        log.info("Notification for alert #{} sent: {} of {} device(s) succeeded",
                event.alertId(), success, tokens.size());
        deviceTokenService.removeInvalid(invalid);
    }

    private MulticastMessage buildMessage(AlertCreatedEvent event, List<String> tokens) {
        String title = event.type() == AlertType.FIRE ? "Fire detected" : "Smoke detected";
        String body = "%s · confidence %d%%".formatted(event.cameraName(), Math.round(event.confidence() * 100));

        return MulticastMessage.builder()
                .addAllTokens(tokens)
                // Uygulama kapalı/arka plandayken Android'in kendisinin göstereceği kısım
                .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                // Uygulamaya giden veri (hepsi String olmak zorunda): dokununca hangi alarm açılacak
                .putData("alertId", Long.toString(event.alertId()))
                .putData("cameraId", Integer.toString(event.cameraId()))
                .putData("type", event.type().name())
                .setAndroidConfig(AndroidConfig.builder()
                        // HIGH: telefonu Doze (derin uyku) modundan uyandırır, gecikmeden teslim edilir
                        .setPriority(AndroidConfig.Priority.HIGH)
                        // Telefon bu süre içinde çevrimiçi olmazsa FCM bildirimi atar (eski alarm sonradan çalmasın)
                        .setTtl(properties.ttl().toMillis())
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(ANDROID_CHANNEL_ID)
                                // Aynı tag'li yeni bildirim eskisinin YERİNE geçer: her kamera için tek satır
                                .setTag("camera-" + event.cameraId())
                                .setColor("#D32F2F")
                                .build())
                        .build())
                .build();
    }

    /**
     * Bu hata "token artık işe yaramaz" mı demek? Öyleyse satırı sileriz.
     * UNREGISTERED: uygulama silinmiş / token süresi dolmuş → kesin sil.
     * INVALID_ARGUMENT: token bozuk OLABİLİR ama mesajın kendisi hatalı da olabilir (11.3'te "hıgh" önceliği
     * böyle reddedildi). Mesaj hatası yüzünden BÜTÜN cihazları silmemek için sadece hata token'dan bahsediyorsa sil.
     * Kod null da gelebilir (FCM ayrıntı vermediyse) → silme.
     */
    private static boolean isInvalidToken(FirebaseMessagingException error) {
        MessagingErrorCode code = error.getMessagingErrorCode();
        if (code == MessagingErrorCode.UNREGISTERED) {
            return true;
        }
        return code == MessagingErrorCode.INVALID_ARGUMENT
                && error.getMessage() != null
                && error.getMessage().toLowerCase(Locale.ROOT).contains("registration token");
    }

    private static String preview(String token) {
        return token.substring(0, Math.min(8, token.length()));
    }
}
