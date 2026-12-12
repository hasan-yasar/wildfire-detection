package com.coreAI.wildfire.alert;

/** AlertRepository istatistik sorgularının satırları (sadece servis içinde kullanılır, dışarı çıkmaz). */
final class AlertStatsRows {

    private AlertStatsRows() {}

    /** Native sorgu satırı (interface projection): takma adlar (day, type, count) getter adlarıyla eşleşir. */
    interface DayTypeCount {
        String getDay();   // 'YYYY-MM-DD' (istemcinin saat diliminde)
        String getType();  // 'FIRE' / 'SMOKE'
        Long getCount();
    }

    /** JPQL "SELECT new" satırı: kamera + tür başına sayı */
    record CameraTypeCount(Integer cameraId, AlertType type, Long count) {}

    /** JPQL "SELECT new" satırı: durum başına sayı */
    record StatusCount(AlertStatus status, Long count) {}
}
