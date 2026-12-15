package com.coreAI.wildfire.alert;

import com.coreAI.wildfire.image.ImageStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Objects;

/** Alarmları fotoğraflarıyla birlikte kalıcı olarak siler. Sadece ADMIN (kural SecurityConfig'de). */
@Service
public class AlertDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AlertDeletionService.class);

    private final AlertRepository alertRepository;
    private final ImageStorageService imageStorageService;

    public AlertDeletionService(AlertRepository alertRepository, ImageStorageService imageStorageService) {
        this.alertRepository = alertRepository;
        this.imageStorageService = imageStorageService;
    }

    /** Listede olup veritabanında olmayan id'ler yok sayılır: başka bir admin az önce silmiş olabilir, sonuç aynı. */
    @Transactional
    public void delete(List<Long> ids, String username) {
        List<Alert> alerts = alertRepository.findAllById(ids);
        if (alerts.isEmpty()) {
            return;
        }
        List<Long> deletedIds = alerts.stream().map(Alert::getId).sorted().toList();
        List<String> images = alerts.stream().map(Alert::getImageFile).filter(Objects::nonNull).toList();

        alertRepository.deleteAllInBatch(alerts); // tek DELETE sorgusu

        // Dosyalar COMMIT'ten sonra silinir: işlem geri alınırsa alarm durur ama fotoğrafı kaybolmuş olurdu
        // (dosya silmenin rollback'i yok).
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                images.forEach(imageStorageService::deleteQuietly);
                log.info("{} alert(s) deleted by '{}': {}", deletedIds.size(), username, deletedIds);
            }
        });
    }
}
