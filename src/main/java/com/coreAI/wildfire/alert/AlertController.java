package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/alerts")   // Bu sınıftaki bütün adresler /api/alerts ile başlar
public class AlertController {

    private final AlertQueryService alertQueryService;
    private final AlertStatusService alertStatusService;
    private final AlertStatsService alertStatsService;
    private final AlertDeletionService alertDeletionService;

    public AlertController(AlertQueryService alertQueryService, AlertStatusService alertStatusService,
                           AlertStatsService alertStatsService, AlertDeletionService alertDeletionService) {
        this.alertQueryService = alertQueryService;
        this.alertStatusService = alertStatusService;
        this.alertStatsService = alertStatsService;
        this.alertDeletionService = alertDeletionService;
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

    // GET /api/alerts/stats?days=30&tz=Europe/Istanbul — kameralar sekmesindeki istatistikler (13.8)
    // "stats" sabit yol olduğu için /{id}'den önce eşleşir
    @GetMapping("/stats")
    public AlertStats stats(@RequestParam(name = "days", defaultValue = "30") int days,
                            @RequestParam(name = "tz", defaultValue = "UTC") String tz) {
        return alertStatsService.stats(days, tz);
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

    // PATCH /api/alerts/6/status  {"status": "ACKNOWLEDGED"}  → güncellenmiş alarm
    // handledBy gövdeden DEĞİL token'dan gelir: kimse başkası adına işaretleme yapamaz
    @PatchMapping("/{id}/status")
    public AlertResponse changeStatus(@PathVariable("id") long id,
                                      @Valid @RequestBody AlertStatusUpdateRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        boolean isAdmin = "ADMIN".equals(jwt.getClaimAsString("role"));
        return alertStatusService.changeStatus(id, request.status(), jwt.getSubject(), isAdmin);
    }

    // DELETE /api/alerts  {"ids": [33, 34]} → 204. Kalıcı; sadece ADMIN (SecurityConfig)
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Valid @RequestBody DeleteAlertsRequest request, @AuthenticationPrincipal Jwt jwt) {
        alertDeletionService.delete(request.ids(), jwt.getSubject());
    }
}
