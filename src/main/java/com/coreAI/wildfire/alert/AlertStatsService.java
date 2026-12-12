package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.camera.Camera;
import com.coreAI.wildfire.camera.CameraRepository;
import com.coreAI.wildfire.common.error.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * İstatistik ekranı (13.8). Sayımları veritabanı yapar (GROUP BY): alarm sayısı binlere çıksa da
 * uygulamaya her seferinde sadece birkaç düzine satır gider.
 */
@Service
public class AlertStatsService {

    static final int MAX_DAYS = 90;

    private final AlertRepository alertRepository;
    private final CameraRepository cameraRepository;
    private final Clock clock = Clock.systemUTC();

    // Tek constructor: Spring bağımlılıkları buradan verir (iki constructor olunca hangisini seçeceğini bilemiyor)
    public AlertStatsService(AlertRepository alertRepository, CameraRepository cameraRepository) {
        this.alertRepository = alertRepository;
        this.cameraRepository = cameraRepository;
    }

    @Transactional(readOnly = true)
    public AlertStats stats(int days, String tz) {
        if (days < 1 || days > MAX_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_DAYS);
        }
        ZoneId zone = parseZone(tz);

        // Pencere: bugün dahil son N takvim günü, istemcinin saat diliminde.
        // days=7, bugün 12 Aralık → 6 Aralık 00:00 (yerel) ile şu an arası.
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate fromDate = today.minusDays(days - 1L);
        Instant since = fromDate.atStartOfDay(zone).toInstant();

        // 1) Günlük sayılar → eksik günleri 0 ile doldur (grafikte boşluk değil sıfır çubuk görünsün)
        Map<LocalDate, long[]> perDay = new HashMap<>(); // [0] = fire, [1] = smoke
        long fire = 0, smoke = 0;
        for (var row : alertRepository.countPerDayAndType(since, zone.getId())) {
            long[] counts = perDay.computeIfAbsent(LocalDate.parse(row.getDay()), d -> new long[2]);
            if (AlertType.FIRE.name().equals(row.getType())) {
                counts[0] += row.getCount();
                fire += row.getCount();
            } else {
                counts[1] += row.getCount();
                smoke += row.getCount();
            }
        }
        List<AlertStats.DayCount> daily = new ArrayList<>(days);
        for (LocalDate d = fromDate; !d.isAfter(today); d = d.plusDays(1)) {
            long[] c = perDay.getOrDefault(d, new long[2]);
            daily.add(new AlertStats.DayCount(d, c[0], c[1]));
        }

        // 2) Kamera başına: etkin bütün kameralar listede (tespiti olmayan da 0 ile görünsün)
        Map<Integer, long[]> perCamera = new HashMap<>();
        for (var row : alertRepository.countPerCameraAndType(since)) {
            long[] c = perCamera.computeIfAbsent(row.cameraId(), id -> new long[2]);
            c[row.type() == AlertType.FIRE ? 0 : 1] += row.count();
        }
        List<AlertStats.CameraCount> cameras = new ArrayList<>();
        for (Camera camera : cameraRepository.findByActiveTrueOrderById()) {
            long[] c = perCamera.getOrDefault(camera.getId(), new long[2]);
            cameras.add(new AlertStats.CameraCount(camera.getId(), camera.getName(), c[0], c[1]));
        }

        // 3) Durumlar ve yanlış alarm oranı (sadece işaretlenmişler içinde: NEW henüz karar verilmemiş demek)
        Map<AlertStatus, Long> perStatus = new EnumMap<>(AlertStatus.class);
        for (var row : alertRepository.countPerStatus(since)) {
            perStatus.put(row.status(), row.count());
        }
        long newCount = perStatus.getOrDefault(AlertStatus.NEW, 0L);
        long acknowledged = perStatus.getOrDefault(AlertStatus.ACKNOWLEDGED, 0L);
        long falseAlarm = perStatus.getOrDefault(AlertStatus.FALSE_ALARM, 0L);
        long handled = acknowledged + falseAlarm;
        Double falseAlarmRate = handled == 0 ? null : (double) falseAlarm / handled;

        return new AlertStats(days, zone.getId(), fromDate, today,
                fire + smoke, fire, smoke,
                newCount, acknowledged, falseAlarm, falseAlarmRate,
                alertRepository.averageTimeToDetection(since),
                alertRepository.averageResponseSeconds(since),
                daily, cameras);
    }

    /**
     * Sadece bölge adları ("Europe/Istanbul", "UTC") kabul edilir. "GMT+3" gibi ofset yazımlarını
     * PostgreSQL POSIX kuralıyla TERS işaretle yorumlar (GMT+3 = UTC−3) → sessizce yanlış gün olurdu.
     */
    private static ZoneId parseZone(String tz) {
        if (tz == null || !ZoneId.getAvailableZoneIds().contains(tz)) {
            throw new BadRequestException("Unknown time zone: use a region name such as Europe/Istanbul");
        }
        return ZoneId.of(tz);
    }
}
