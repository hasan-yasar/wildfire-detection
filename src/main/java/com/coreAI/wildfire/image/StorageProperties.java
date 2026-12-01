package com.coreAI.wildfire.image;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "storage")
public record StorageProperties(
        String imageDir,
        long maxImageBytes
) {
}
