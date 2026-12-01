package com.coreAI.wildfire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan   // FlaskProperties gibi ayar sınıflarını bul ve doldur
@EnableScheduling              // @Scheduled ile işaretli metotları zamanlayıcıyla çalıştır
public class WildfireDetectionApplication {

	public static void main(String[] args) {
		SpringApplication.run(WildfireDetectionApplication.class, args);
	}
}