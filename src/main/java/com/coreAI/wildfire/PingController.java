package com.coreAI.wildfire;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Sağlık kontrolü uç noktası.
 * Tarayıcının, telefonun ve Flask'ın backend'e ağ üzerinden ulaşabildiğini doğrulamak için kullanıyoruz.
 */
@RestController
public class PingController {

    @GetMapping("/api/ping")
    public Map<String, Object> ping() {
        return Map.of("status", "ok", "time", Instant.now());
    }
}