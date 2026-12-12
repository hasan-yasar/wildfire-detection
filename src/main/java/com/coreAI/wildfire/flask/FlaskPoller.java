package com.coreAI.wildfire.flask;

import com.coreAI.wildfire.alert.AlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Her saniye Flask'ın durumunu okur ve "normalden alarma geçiş" anını yakalar.
 */
@Component
public class FlaskPoller {

    private static final Logger log = LoggerFactory.getLogger(FlaskPoller.class);

    private final FlaskClient flaskClient;
    private final AlertService alertService;

    // Her kameranın bir önceki yoklamadaki alarm durumu (yükselen kenarı bulmak için).
    // Sadece poller'ın kendi thread'i dokunuyor → düz HashMap yeterli.
    private final Map<Integer, Boolean> lastAlarmState = new HashMap<>();

    // Flask'ın son yoklamada söylediği alarm durumu (GET /api/cameras için).
    // Bunu HTTP istekleri BAŞKA thread'lerden okuyor → ConcurrentHashMap (HashMap aynı anda
    // yazılıp okunursa bozuk/eski veri görülebilir).
    private final Map<Integer, Boolean> liveAlarms = new ConcurrentHashMap<>();

    // Flask'a son yoklamada ulaşılabildi mi? volatile: bir thread'in yazdığını diğerleri hemen görsün.
    private volatile boolean flaskReachable = true;

    public FlaskPoller(FlaskClient flaskClient, AlertService alertService) {
        this.flaskClient = flaskClient;
        this.alertService = alertService;
    }

    @Scheduled(fixedDelayString = "${flask.poll-interval-ms}")
    public void poll() {
        FlaskStatusResponse status;
        try {
            status = flaskClient.fetchStatus();
        } catch (RestClientException e) {
            if (flaskReachable) {
                log.warn("Flask is unreachable: {}", e.getMessage());
                flaskReachable = false;
            }
            return;
        }

        if (!flaskReachable) {
            log.info("Flask is reachable again");
            flaskReachable = true;
        }
        if (status == null || status.cameras() == null) {
            return;
        }

        for (FlaskCameraState camera : status.cameras()) {
            liveAlarms.put(camera.camId(), camera.alarm());

            boolean wasAlarm = lastAlarmState.getOrDefault(camera.camId(), false);
            boolean isAlarm = camera.alarm();

            if (isAlarm && !wasAlarm) {
                // Görüntüyü veritabanı işleminin DIŞINDA, tespit anına en yakın zamanda al
                byte[] snapshot = fetchSnapshotSafely(camera.camId());
                try {
                    alertService.createFromFlask(camera, snapshot);
                } catch (RuntimeException e) {
                    log.error("Could not save alert for camera {}", camera.camId(), e);
                    continue;
                }
            }
            lastAlarmState.put(camera.camId(), isAlarm);
        }
    }

    /**
     * Kameraların şu anki alarm durumu (kamera id → alarm var mı).
     * Flask'a ulaşılamıyorsa ya da henüz hiç yoklama yapılmadıysa boş map: "bilmiyoruz" demek.
     */
    public Map<Integer, Boolean> currentAlarms() {
        return flaskReachable ? Map.copyOf(liveAlarms) : Map.of();
    }

    /** Görüntü alınamazsa null döner; alarm yine de kaydedilir. */
    private byte[] fetchSnapshotSafely(int cameraId) {
        try {
            return flaskClient.fetchSnapshot(cameraId);
        } catch (RestClientException e) {
            log.warn("Could not fetch snapshot for camera {}: {}", cameraId, e.getMessage());
            return null;
        }
    }
}