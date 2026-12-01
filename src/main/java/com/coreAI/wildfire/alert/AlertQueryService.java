package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.common.PageResponse;
import com.coreAI.wildfire.image.ImageStorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

// Uygulamanın okuduğu her şey burada. Alarm oluşturma (yazma) AlertService'te kalıyor.
@Service
public class AlertQueryService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "receivedAt");

    private final AlertRepository alertRepository;
    private final ImageStorageService imageStorageService;

    public AlertQueryService(AlertRepository alertRepository, ImageStorageService imageStorageService) {
        this.alertRepository = alertRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AlertResponse> list(AlertStatus status, int page, int size) {
        // Kullanıcı ?size=100000 gönderse bile en fazla 50 kayıt; negatif sayfa numarası 0 olur
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), NEWEST_FIRST);

        Page<Alert> alerts = (status == null)
                ? alertRepository.findAll(pageable)
                : alertRepository.findByStatus(status, pageable);

        // Page.map: içerikteki her Alert'i AlertResponse'a çevirir, sayfa bilgilerini korur
        return PageResponse.from(alerts.map(AlertResponse::from));
    }

    @Transactional(readOnly = true)
    public AlertResponse get(long id) {
        return alertRepository.findWithCameraById(id)
                .map(AlertResponse::from)
                .orElseThrow(() -> notFound("Alert not found"));
    }

    // İşlem yok: dosya okunurken veritabanı bağlantısı boşta kalsın
    public byte[] getImage(long id) {
        Alert alert = alertRepository.findById(id).orElseThrow(() -> notFound("Alert not found"));
        if (alert.getImageFile() == null) {
            throw notFound("Alert has no image");
        }
        // load() dosya adını tekrar doğruluyor (regex + path traversal kontrolü)
        return imageStorageService.load(alert.getImageFile())
                .orElseThrow(() -> notFound("Image file not found"));
    }

    @Transactional(readOnly = true)
    public AlertSummary summary() {
        long newCount = alertRepository.countByStatus(AlertStatus.NEW);
        long last24h = alertRepository.countByReceivedAtAfter(Instant.now().minus(Duration.ofHours(24)));
        Instant lastAlertAt = alertRepository.findFirstByOrderByReceivedAtDesc()
                .map(Alert::getReceivedAt)
                .orElse(null);                       // Hiç alarm yoksa null
        return new AlertSummary(newCount, last24h, lastAlertAt);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}