package com.coreAI.wildfire.alert;

import java.time.LocalDate;
import java.util.List;

/**
 * GET /api/alerts/stats cevabı: son N günün istatistikleri (13.8).
 * Günler istemcinin saat diliminde (tz) sayılır: Türkiye'de 01:30'daki tespit UTC'de bir önceki güne düşerdi.
 *
 * @param falseAlarmRate      işaretlenmiş alarmlar içinde yanlış alarm oranı (0–1); hiç işaretlenen yoksa null
 * @param avgDetectionSeconds modelin ortalama tespit süresi (Ferit'in time_to_detection_sec); veri yoksa null
 * @param avgResponseSeconds  tespitten operatörün işaretlemesine kadar geçen ortalama süre; veri yoksa null
 * @param daily               fromDate..toDate arasındaki HER gün (tespit olmayan gün 0 ile), eskiden yeniye
 * @param cameras             etkin bütün kameralar (tespiti olmayan 0 ile), id sırasıyla
 */
public record AlertStats(
        int days,
        String timeZone,
        LocalDate fromDate,
        LocalDate toDate,
        long total,
        long fire,
        long smoke,
        long newCount,
        long acknowledgedCount,
        long falseAlarmCount,
        Double falseAlarmRate,
        Double avgDetectionSeconds,
        Double avgResponseSeconds,
        List<DayCount> daily,
        List<CameraCount> cameras) {

    public record DayCount(LocalDate date, long fire, long smoke) {}

    public record CameraCount(int cameraId, String name, long fire, long smoke) {}
}
