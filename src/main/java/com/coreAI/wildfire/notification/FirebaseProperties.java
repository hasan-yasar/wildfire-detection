package com.coreAI.wildfire.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.properties içindeki "firebase." ayarları.
 * credentialsPath: servis hesabı JSON dosyasının yolu (.env'deki FIREBASE_CREDENTIALS_PATH).
 * Dosyanın kendisi gizlidir ve repo dışında durur; burada sadece yolu var.
 */
@ConfigurationProperties(prefix = "firebase")
public record FirebaseProperties(String credentialsPath) {
}
