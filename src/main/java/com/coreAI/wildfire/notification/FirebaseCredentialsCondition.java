package com.coreAI.wildfire.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * FirebaseConfig'in bean'leri sadece servis hesabı dosyası okunabiliyorsa oluşturulur.
 * Dosya yoksa uygulama yine açılır; sadece bildirimler kapalı olur (11. adım kararı).
 * Spring Boot'un kendi otomatik ayarları da aynı mantıkla çalışır (@ConditionalOnClass vb.).
 */
class FirebaseCredentialsCondition implements Condition {

    private static final Logger log = LoggerFactory.getLogger(FirebaseCredentialsCondition.class);

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        // Bu aşamada @ConfigurationProperties henüz bağlanmadı; ayarı doğrudan Environment'tan okuyoruz
        String path = context.getEnvironment().getProperty("firebase.credentials-path");
        if (path == null || path.isBlank()) {
            log.warn("Push notifications are DISABLED: firebase.credentials-path is not set");
            return false;
        }
        if (!Files.isReadable(Path.of(path))) {
            log.warn("Push notifications are DISABLED: credentials file not readable at {}", path);
            return false;
        }
        return true;
    }
}
