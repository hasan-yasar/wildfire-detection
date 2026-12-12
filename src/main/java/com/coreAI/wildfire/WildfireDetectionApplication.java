package com.coreAI.wildfire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Locale;

@SpringBootApplication
@ConfigurationPropertiesScan   // FlaskProperties gibi ayar sınıflarını bul ve doldur
@EnableScheduling              // @Scheduled ile işaretli metotları zamanlayıcıyla çalıştır
@EnableAsync                   // @Async metotları ayrı bir thread havuzunda çalıştır (bildirim gönderimi)
public class WildfireDetectionApplication {

	public static void main(String[] args) {
		// Bilgisayar Türkçe olunca bazı kütüphaneler "HIGH".toLowerCase() → "hıgh" (noktasız ı) üretiyor;
		// Firebase bu yüzden bildirim önceliğini "hıgh" diye gönderdi ve FCM reddetti (11.3).
		// Kendi kodumuzda Locale.ROOT kullanıyoruz ama kütüphanelerin içini değiştiremeyiz: varsayılanı sabitliyoruz.
		Locale.setDefault(Locale.ROOT);
		SpringApplication.run(WildfireDetectionApplication.class, args);
	}
}