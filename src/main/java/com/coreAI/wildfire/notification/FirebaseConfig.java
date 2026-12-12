package com.coreAI.wildfire.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Firebase Admin SDK'yı servis hesabı dosyasıyla başlatır ve FirebaseMessaging bean'ini sunar.
 * Dosya yoksa (FirebaseCredentialsCondition) bu sınıftaki bean'lerin hiçbiri oluşmaz.
 */
@Configuration
@Conditional(FirebaseCredentialsCondition.class)
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    /** destroyMethod: Spring kapanırken Firebase'in iç thread'lerini de düzgünce kapat. */
    @Bean(destroyMethod = "delete")
    public FirebaseApp firebaseApp(FirebaseProperties properties) throws IOException {
        GoogleCredentials credentials;
        // try-with-resources: dosya okunduktan sonra her durumda kapatılır
        try (InputStream in = Files.newInputStream(Path.of(properties.credentialsPath()))) {
            credentials = GoogleCredentials.fromStream(in);
        }

        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(credentials)
                .build();

        FirebaseApp app = FirebaseApp.initializeApp(options);
        // Proje kimliği gizli değil; doğru projeye bağlandığımızı logdan görelim (anahtarın kendisi asla loglanmaz)
        // (options.getProjectId() sadece elle verilirse dolu olur; proje kimliği servis hesabı dosyasının içinde)
        String projectId = credentials instanceof ServiceAccountCredentials sa ? sa.getProjectId() : "unknown";
        log.info("Firebase initialized for project {}", projectId);
        return app;
    }

    /** Bildirim göndermek için kullanacağımız nesne (11.3'te NotificationService kullanacak). */
    @Bean
    public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
        return FirebaseMessaging.getInstance(firebaseApp);
    }
}
