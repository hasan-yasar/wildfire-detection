package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.common.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.time.Duration;

@RestController
@RequestMapping("/api/alerts")   // Bu sınıftaki bütün adresler /api/alerts ile başlar
public class AlertController {

    private final AlertQueryService alertQueryService;

    public AlertController(AlertQueryService alertQueryService) {
        this.alertQueryService = alertQueryService;
    }

    // GET /api/alerts?status=NEW&page=0&size=20  (hepsi isteğe bağlı)
    @GetMapping
    public PageResponse<AlertResponse> list(
            @RequestParam(name = "status", required = false) AlertStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return alertQueryService.list(status, page, size);
    }

    // GET /api/alerts/6
    @GetMapping("/{id}")
    public AlertResponse get(@PathVariable("id") long id) {
        return alertQueryService.get(id);
    }

    // GET /api/alerts/summary — ana ekrandaki durum kartı
    @GetMapping("/summary")
    public AlertSummary summary() {
        return alertQueryService.summary();
    }

    // GET /api/alerts/6/image — tespit anının fotoğrafı
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable("id") long id) {
        byte[] jpeg = alertQueryService.getImage(id);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)                                   // Content-Type: image/jpeg
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate()) // Fotoğraf değişmez → önbelleğe al
                .body(jpeg);
    }
}