package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operatörlerin alarm durumunu değiştirmesi. (AlertService: poller'ın alarm oluşturması; AlertQueryService: okuma.)
 *
 * Kurallar (Hasan'ın kararı, 10.5):
 *   NEW → ACKNOWLEDGED / FALSE_ALARM          : herkes (OPERATOR, ADMIN)
 *   ACKNOWLEDGED / FALSE_ALARM → NEW (reopen) : sadece ADMIN
 *   Diğer her şey (zaten işaretlenmiş alarmı tekrar işaretlemek, Ack → False alarm) : 409
 */
@Service
public class AlertStatusService {

    private static final Logger log = LoggerFactory.getLogger(AlertStatusService.class);

    private final AlertRepository alertRepository;

    public AlertStatusService(AlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    /**
     * @param username işlemi yapan (token'daki "sub"; istemcinin gönderdiği bir alandan DEĞİL)
     * @param isAdmin  token'daki rol ADMIN mi
     */
    @Transactional
    public AlertResponse changeStatus(long id, AlertStatus target, String username, boolean isAdmin) {
        // SELECT ... FOR UPDATE: iki operatör aynı anda basarsa ikincisi birincinin işlemini bekler,
        // sonra güncel durumu (ACKNOWLEDGED) görür ve 409 alır. Kilit olmasaydı ikisi de NEW görüp
        // birbirinin üzerine yazabilirdi (race condition).
        Alert alert = alertRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Alert not found"));
        AlertStatus current = alert.getStatus();

        switch (target) {
            case ACKNOWLEDGED, FALSE_ALARM -> {
                if (current != AlertStatus.NEW) {
                    // İkinci operatör ilk kimin işaretlediğini görsün
                    throw new ConflictException("Alert is already " + label(current) + " by " + alert.getHandledBy());
                }
                if (target == AlertStatus.ACKNOWLEDGED) {
                    alert.acknowledge(username);
                } else {
                    alert.markFalseAlarm(username);
                }
            }
            case NEW -> {
                if (!isAdmin) {
                    throw new AccessDeniedException("Only admins can reopen alerts"); // → 403
                }
                if (current == AlertStatus.NEW) {
                    throw new ConflictException("Alert is already new");
                }
                alert.reopen();
            }
        }

        log.info("Alert #{} {} -> {} by '{}'", id, current, target, username);
        // Kamera LAZY: işlem hâlâ açıkken DTO'ya çeviriyoruz (ek bir SELECT, kabul edilebilir)
        return AlertResponse.from(alert);
    }

    private static String label(AlertStatus status) {
        return switch (status) {
            case NEW -> "new";
            case ACKNOWLEDGED -> "acknowledged";
            case FALSE_ALARM -> "marked as false alarm";
        };
    }
}
