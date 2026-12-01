package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.camera.Camera;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * "alerts" tablosunun Java karşılığı.
 * Durum değişiklikleri setter ile değil, kuralları olan metotlarla yapılır.
 */
@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // Numarayı PostgreSQL üretir
    private Long id;

    @Column(name = "event_id", length = 64, unique = true)
    private String eventId;

    // Çok alarm → bir kamera. LAZY: kamerayı sadece gerçekten ihtiyaç olunca yükle
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "camera_id", nullable = false)
    private Camera camera;

    @Enumerated(EnumType.STRING) // Veritabanına "FIRE" yazılır, 0 değil
    @Column(nullable = false, length = 10)
    private AlertType type;

    @Column(nullable = false)
    private double confidence;

    // Ferit'in zamansal analiz metrikleri (V2).
    // Integer/Double (büyük harfli): null olabilirler; int/double null tutamaz
    @Column(name = "persistence_hits")
    private Integer persistenceHits;

    @Column(name = "window_size")
    private Integer windowSize;

    @Column(name = "growth_ratio")
    private Double growthRatio;

    @Column(name = "time_to_detection_sec")
    private Double timeToDetectionSec;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "image_file", length = 100)
    private String imageFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertStatus status;

    @Column(name = "handled_by", length = 50)
    private String handledBy;

    @Column(name = "handled_at")
    private Instant handledAt;

    protected Alert() {
    }

    /** Yeni alarm her zaman NEW durumunda ve "şu an" alınmış olarak başlar. */
    public Alert(String eventId, Camera camera, AlertType type, double confidence,
                 Integer persistenceHits, Integer windowSize, Double growthRatio,
                 Double timeToDetectionSec, Instant detectedAt) {
        this.eventId = eventId;
        this.camera = camera;
        this.type = type;
        this.confidence = confidence;
        this.persistenceHits = persistenceHits;
        this.windowSize = windowSize;
        this.growthRatio = growthRatio;
        this.timeToDetectionSec = timeToDetectionSec;
        this.detectedAt = detectedAt;
        this.receivedAt = Instant.now();
        this.status = AlertStatus.NEW;
    }

    /** Bir operatör alarmla ilgilenmeye başladı. */
    public void acknowledge(String username) {
        this.status = AlertStatus.ACKNOWLEDGED;
        this.handledBy = username;
        this.handledAt = Instant.now();
    }

    /** Kontrol edildi, gerçek yangın değil. */
    public void markFalseAlarm(String username) {
        this.status = AlertStatus.FALSE_ALARM;
        this.handledBy = username;
        this.handledAt = Instant.now();
    }

    /** Yanlışlıkla işaretlendiyse tekrar yeni duruma al. */
    public void reopen() {
        this.status = AlertStatus.NEW;
        this.handledBy = null;
        this.handledAt = null;
    }

    /** Tespit anının görüntüsünü alarma bağla. */
    public void attachImage(String fileName) {
        this.imageFile = fileName;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Camera getCamera() { return camera; }
    public AlertType getType() { return type; }
    public double getConfidence() { return confidence; }
    public Integer getPersistenceHits() { return persistenceHits; }
    public Integer getWindowSize() { return windowSize; }
    public Double getGrowthRatio() { return growthRatio; }
    public Double getTimeToDetectionSec() { return timeToDetectionSec; }
    public Instant getDetectedAt() { return detectedAt; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getImageFile() { return imageFile; }
    public AlertStatus getStatus() { return status; }
    public String getHandledBy() { return handledBy; }
    public Instant getHandledAt() { return handledAt; }
}