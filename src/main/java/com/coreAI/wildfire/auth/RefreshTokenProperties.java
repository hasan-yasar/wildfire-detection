package com.coreAI.wildfire.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** application.properties: security.refresh-token.ttl=30d */
@ConfigurationProperties(prefix = "security.refresh-token")
public record RefreshTokenProperties(Duration ttl) {
}
