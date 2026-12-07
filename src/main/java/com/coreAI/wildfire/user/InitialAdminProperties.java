package com.coreAI.wildfire.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.properties: initial-admin.username / initial-admin.password
 * (değerleri .env'deki ADMIN_USERNAME / ADMIN_PASSWORD'den gelir).
 */
@ConfigurationProperties(prefix = "initial-admin")
public record InitialAdminProperties(
        String username,
        String password
) {
    // record'un otomatik toString'i şifreyi de yazardı; loga düşmesin diye gizliyoruz
    @Override
    public String toString() {
        return "InitialAdminProperties[username=" + username + ", password=***]";
    }
}
