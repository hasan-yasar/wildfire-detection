package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.camera.Camera;
import com.coreAI.wildfire.camera.CameraRepository;
import com.coreAI.wildfire.flask.FlaskCameraState;
import com.coreAI.wildfire.flask.FlaskProperties;
import com.coreAI.wildfire.image.ImageStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final DateTimeFormatter FLASK_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AlertRepository alertRepository;
    private final CameraRepository cameraRepository;
    private final FlaskProperties flaskProperties;
    private final ImageStorageService imageStorageService;
    private final ApplicationEventPublisher eventPublisher;

    public AlertService(AlertRepository alertRepository, CameraRepository cameraRepository,
                        FlaskProperties flaskProperties, ImageStorageService imageStorageService,
                        ApplicationEventPublisher eventPublisher) {
        this.alertRepository = alertRepository;
        this.cameraRepository = cameraRepository;
        this.flaskProperties = flaskProperties;
        this.imageStorageService = imageStorageService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Flask'ın bildirdiği kamera durumundan yeni bir alarm oluşturur.
     * snapshot null olabilir: görüntü alınamasa da alarm kaydedilir.
     */
    @Transactional
    public Optional<Alert> createFromFlask(FlaskCameraState state, byte[] snapshot) {
        String eventId = "cam" + state.camId() + "-" + state.updatedAt();
        if (alertRepository.existsByEventId(eventId)) {
            return Optional.empty();
        }

        Camera camera = cameraRepository.findById(state.camId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown camera id: " + state.camId()));

        AlertType type = state.fireDetected() ? AlertType.FIRE : AlertType.SMOKE;

        Alert alert = new Alert(
                eventId,
                camera,
                type,
                state.confidence(),
                state.persistenceHits(),
                state.windowSize(),
                state.growthRatio(),
                state.timeToDetectionSec(),
                parseFlaskTime(state.updatedAt())
        );

        String imageFile = storeSnapshot(snapshot, state.camId());
        alert.attachImage(imageFile);

        try {
            // saveAndFlush: SQL'i hemen çalıştır, hata varsa burada yakalayalım
            alertRepository.saveAndFlush(alert);
        } catch (RuntimeException e) {
            imageStorageService.deleteQuietly(imageFile); // Kayıt başarısızsa yetim dosya kalmasın
            throw e;
        }

        log.info("New alert #{}: camera {} ({}), type={}, confidence={}, image={}",
                alert.getId(), camera.getId(), camera.getName(), type, state.confidence(),
                imageFile != null ? imageFile : "none");

        // "Alarm oluştu" ilanı. Dinleyiciler (bildirim) bunu işlem COMMIT olduktan sonra alır;
        // kayıt geri alınırsa (rollback) olay hiç teslim edilmez → var olmayan alarm için bildirim gitmez.
        eventPublisher.publishEvent(new AlertCreatedEvent(
                alert.getId(), camera.getId(), camera.getName(), type, state.confidence(), alert.getDetectedAt()));
        return Optional.of(alert);
    }

    /** Görüntüyü kaydetmeye çalışır; başarısız olursa null döner ama alarmı engellemez. */
    private String storeSnapshot(byte[] snapshot, int cameraId) {
        if (snapshot == null) {
            return null;
        }
        try {
            return imageStorageService.saveJpeg(snapshot);
        } catch (IllegalArgumentException e) {
            log.warn("Snapshot from camera {} rejected: {}", cameraId, e.getMessage());
            return null;
        }
    }

    /** "2026-11-30 15:20:45" (İstanbul saati) → Instant (UTC) */
    private Instant parseFlaskTime(String value) {
        if (value == null) {
            return Instant.now();
        }
        try {
            return LocalDateTime.parse(value, FLASK_TIME)
                    .atZone(flaskProperties.timeZone())
                    .toInstant();
        } catch (DateTimeParseException e) {
            log.warn("Could not parse Flask time '{}', using current time", value);
            return Instant.now();
        }
    }
}