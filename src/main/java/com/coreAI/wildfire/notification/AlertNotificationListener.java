package com.coreAI.wildfire.notification;

import com.coreAI.wildfire.alert.AlertCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AlertService'in yayınladığı "alarm oluştu" olayını dinler ve bildirimi başlatır.
 */
@Component
public class AlertNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(AlertNotificationListener.class);

    private final PushNotificationService pushNotificationService;

    public AlertNotificationListener(PushNotificationService pushNotificationService) {
        this.pushNotificationService = pushNotificationService;
    }

    /**
     * AFTER_COMMIT: alarm veritabanına kesin yazıldıktan SONRA çalışır (rollback olursa hiç çalışmaz).
     * @Async: ayrı bir thread'de çalışır. FCM yavaş cevap verse bile poller'ın 1 sn'lik döngüsü beklemez.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(AlertCreatedEvent event) {
        try {
            pushNotificationService.sendNewAlert(event);
        } catch (RuntimeException e) {
            // Ayrı thread'deki hata kimseye ulaşmaz; en azından hangi alarm olduğunu loga yazalım
            log.error("Could not send notification for alert #{}", event.alertId(), e);
        }
    }
}
