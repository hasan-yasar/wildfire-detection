package com.coreAI.wildfire.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * application.properties içindeki "security.jwt." ayarları.
 * secret: .env'deki JWT_SECRET (Base64, en az 32 byte = 256 bit)
 */
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        String secret,
        String issuer,            // Token'ı kimin ürettiği ("iss"); doğrulamada da kontrol edilir
        Duration accessTokenTtl   // "15m" yazınca Spring Duration'a çevirir
) {
    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", accessTokenTtl=" + accessTokenTtl + ", secret=***]";
    }
}
