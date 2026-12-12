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
}
