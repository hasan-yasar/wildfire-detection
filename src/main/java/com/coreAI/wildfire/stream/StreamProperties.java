package com.coreAI.wildfire.stream;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

/**
 * application.properties içindeki "camera.stream." ayarları (canlı yayın aktarıcısı).
 *
 * @param maxDuration       bir yayın en fazla bu kadar sürer, sonra düzgünce biter; uygulama yeniden bağlanır
 *                          (JWT sadece bağlanırken kontrol edildiği için oturumu biten kullanıcı en geç bu sürede kesilir)
 * @param firstFrameTimeout ilk kare bu sürede gelmezse 503
 * @param connectTimeout    Flask'a bağlanma süresi
 * @param readTimeout       Flask bu kadar süre hiç veri göndermezse bağlantı ölü sayılır
 * @param maxViewers        bütün kullanıcılar için aynı anda açık yayın sınırı
 * @param maxViewersPerUser bir kullanıcının aynı anda açabileceği yayın sayısı (ızgara 4 + geçişler)
 * @param maxFrameSize      bundan büyük "kare" bozuk veri sayılır ve atılır
 */
@ConfigurationProperties(prefix = "camera.stream")
public record StreamProperties(
        Duration maxDuration,
        Duration firstFrameTimeout,
        Duration connectTimeout,
        Duration readTimeout,
        int maxViewers,
        int maxViewersPerUser,
        DataSize maxFrameSize
) {
}
