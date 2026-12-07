package com.coreAI.wildfire.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security ayarları.
 *
 * ⚠️ 10.1: GEÇİCİ olarak her isteğe izin veriliyor. Security bağımlılığı eklenince Spring varsayılan olarak
 * her şeyi kilitler; 10.2 (giriş + JWT) bitene kadar uygulama çalışmaya devam etsin diye böyle bırakıldı.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CSRF saldırısı tarayıcının cookie'yi kendiliğinden göndermesine dayanır.
                // Biz cookie değil Authorization başlığı kullanacağız → CSRF koruması gereksiz.
                .csrf(csrf -> csrf.disable())
                // Sunucu oturum (HttpSession) tutmaz; her istek kendi token'ıyla gelir
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll()   // 10.2'de: sadece /api/auth/** ve /api/ping açık kalacak
                );
        return http.build();
    }

    /** Şifreleri BCrypt ile hash'ler. Her hash'e rastgele "tuz" (salt) eklenir: aynı şifre → farklı hash. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
