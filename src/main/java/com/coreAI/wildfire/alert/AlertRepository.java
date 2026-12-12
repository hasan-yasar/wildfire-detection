package com.coreAI.wildfire.alert;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    // Poller'ın kullandığı mevcut metot (tekrar kaydı önlemek için)
    boolean existsByEventId(String eventId);

    // --- Liste sorguları: kamerayı tek JOIN ile birlikte getir (N+1 önlemi) ---

    @Override
    @EntityGraph(attributePaths = "camera")
    Page<Alert> findAll(Pageable pageable);          // Filtresiz liste

    @EntityGraph(attributePaths = "camera")
    Page<Alert> findByStatus(AlertStatus status, Pageable pageable);  // ?status=NEW gibi filtreli liste

    // Detay: "find" ile "By" arasındaki "WithCamera" sadece açıklama; Spring onu yok sayar
    @EntityGraph(attributePaths = "camera")
    Optional<Alert> findWithCameraById(Long id);

    // Durum değiştirirken: satırı kilitle (SELECT ... FOR UPDATE). Kamera bilerek JOIN'lenmiyor:
    // kamera satırı da kilitlenirse poller o kameraya yeni alarm eklerken beklemek zorunda kalırdı.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Alert a WHERE a.id = :id")
    Optional<Alert> findForUpdateById(@Param("id") long id);

    // --- Özet kartı için sayımlar (kamera gerekmiyor, JOIN yok) ---

    long countByStatus(AlertStatus status);              // Aktif (NEW) alarm sayısı
    long countByReceivedAtAfter(Instant since);          // Son 24 saatteki alarm sayısı
    Optional<Alert> findFirstByOrderByReceivedAtDesc();  // En son alarm (zamanı için)

    // --- Kamera ızgarası için: kamera başına belirli durumdaki alarm sayısı ---
    // Tek sorgu: SELECT camera_id, count(*) ... GROUP BY camera_id. Alarmı olmayan kamera listede hiç yer almaz.
    @Query("""
            SELECT new com.coreAI.wildfire.alert.CameraAlertCount(a.camera.id, COUNT(a))
            FROM Alert a
            WHERE a.status = :status
            GROUP BY a.camera.id
            """)
    List<CameraAlertCount> countByStatusPerCamera(@Param("status") AlertStatus status);

    // --- İstatistikler (13.8): hepsi "since" anından sonraki tespitler (detected_at) üzerinde ---

    // Gün + tür başına sayı. Native SQL: gün sınırı istemcinin saat diliminde çizilmeli
    // (AT TIME ZONE), JPQL bunu taşınabilir şekilde yapamıyor. tz servis içinde doğrulanıyor.
    @Query(value = """
            SELECT to_char(a.detected_at AT TIME ZONE :tz, 'YYYY-MM-DD') AS day,
                   a.type AS type,
                   COUNT(*) AS count
            FROM alerts a
            WHERE a.detected_at >= :since
            GROUP BY 1, 2
            """, nativeQuery = true)
    List<AlertStatsRows.DayTypeCount> countPerDayAndType(@Param("since") Instant since, @Param("tz") String tz);

    @Query("""
            SELECT new com.coreAI.wildfire.alert.AlertStatsRows$CameraTypeCount(a.camera.id, a.type, COUNT(a))
            FROM Alert a
            WHERE a.detectedAt >= :since
            GROUP BY a.camera.id, a.type
            """)
    List<AlertStatsRows.CameraTypeCount> countPerCameraAndType(@Param("since") Instant since);

    @Query("""
            SELECT new com.coreAI.wildfire.alert.AlertStatsRows$StatusCount(a.status, COUNT(a))
            FROM Alert a
            WHERE a.detectedAt >= :since
            GROUP BY a.status
            """)
    List<AlertStatsRows.StatusCount> countPerStatus(@Param("since") Instant since);

    // AVG boş kümede NULL döner → Double (null olabilir)
    @Query("SELECT AVG(a.timeToDetectionSec) FROM Alert a WHERE a.detectedAt >= :since")
    Double averageTimeToDetection(@Param("since") Instant since);

    // Müdahale süresi: sadece işaretlenmiş (NEW olmayan) alarmlar. İki zaman farkını saniyeye çevirmek
    // veritabanına özgü (EXTRACT EPOCH) → native.
    @Query(value = """
            SELECT CAST(AVG(EXTRACT(EPOCH FROM (a.handled_at - a.detected_at))) AS double precision)
            FROM alerts a
            WHERE a.detected_at >= :since AND a.status <> 'NEW' AND a.handled_at IS NOT NULL
            """, nativeQuery = true)
    Double averageResponseSeconds(@Param("since") Instant since);
}
