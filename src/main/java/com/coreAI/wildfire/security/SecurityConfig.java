package com.coreAI.wildfire.security;

import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.HeaderWriterFilter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * Spring Security ayarları: hangi adres açık, hangisi token ister; JWT nasıl üretilir ve doğrulanır.
 */
@Configuration
public class SecurityConfig {

    private static final int MIN_SECRET_BYTES = 32; // HS256 için en az 256 bit

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationConverter jwtAuthenticationConverter,
                                                   ActiveUserCheck activeUserCheck,
                                                   SecurityProblemHandlers problemHandlers) throws Exception {
        // İmzası doğru token'ı yetkiye çevirmeden önce: sahibi hâlâ etkin mi? (15. adım)
        // Değilse 401 → uygulama token yenilemeyi dener, o da reddedilir → giriş ekranı.
        Converter<Jwt, AbstractAuthenticationToken> activeUserConverter = jwt -> {
            if (!activeUserCheck.isActive(jwt.getSubject(), jwt.getIssuedAt())) {
                throw new InvalidBearerTokenException("User is disabled or no longer exists");
            }
            return jwtAuthenticationConverter.convert(jwt);
        };

        http
                // CSRF saldırısı tarayıcının cookie'yi kendiliğinden göndermesine dayanır.
                // Biz cookie değil Authorization başlığı kullanıyoruz → CSRF koruması gereksiz.
                .csrf(csrf -> csrf.disable())
                // Sunucu oturum (HttpSession) tutmaz; her istek kendi token'ıyla gelir
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Güvenlik başlıklarını (X-Frame-Options, Cache-Control…) isteğin BAŞINDA yaz. Varsayılan "sonda
                // yazmak": canlı yayında (StreamingResponseBody) istek thread'i başlıkları sonda yazarken yayın
                // thread'i ilk kareyi gönderip aynı başlık listesine dokunuyordu → Tomcat'te NullPointerException,
                // bağlantı boş kapanıyordu (12.3'te log'da görüldü). Başta yazınca aynı anda iki thread olmuyor.
                .headers(headers -> headers.addObjectPostProcessor(new ObjectPostProcessor<HeaderWriterFilter>() {
                    @Override
                    public <O extends HeaderWriterFilter> O postProcess(O filter) {
                        filter.setShouldWriteHeadersEagerly(true);
                        return filter;
                    }
                }))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/ping").permitAll()                       // sağlık kontrolü
                        // Token'ı olmayan (ya da süresi dolan) buradan alır; kimliği şifre veya refresh token kanıtlar
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll()
                        // Kayıt (15. adım): kimliği davet kodu kanıtlar
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        // Şifremi unuttum (16. adım): kimliği admin'in verdiği sıfırlama kodu kanıtlar
                        .requestMatchers(HttpMethod.POST, "/api/auth/reset-password").permitAll()
                        .requestMatchers("/error").permitAll()   // Spring'in hata sayfası (401/404 gövdeleri buradan gelir)
                        .requestMatchers("/api/users/**").hasRole("ADMIN")   // kullanıcı yönetimi: sadece ADMIN (değilse 403)
                        .requestMatchers("/api/invites/**").hasRole("ADMIN") // davet kodları: sadece ADMIN (15. adım)
                        .requestMatchers(HttpMethod.DELETE, "/api/alerts/**").hasRole("ADMIN") // alarm silme: sadece ADMIN
                        .anyRequest().authenticated()            // geri kalan HER ŞEY geçerli bir token ister (her iki rol)
                )
                // "Authorization: Bearer <jwt>" başlığını oku, JwtDecoder ile doğrula
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(activeUserConverter))
                        // Token geçersiz/süresi dolmuş → 401, Problem Details gövdesiyle
                        .authenticationEntryPoint(problemHandlers.authenticationEntryPoint())
                        .accessDeniedHandler(problemHandlers.accessDeniedHandler()))
                // Token hiç yok → 401; rol yetmiyor → 403 (aynı biçimde)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problemHandlers.authenticationEntryPoint())
                        .accessDeniedHandler(problemHandlers.accessDeniedHandler()));
        return http.build();
    }

    /** .env'deki Base64 anahtarı HMAC-SHA256 anahtarına çevirir. Eksik veya kısa ise uygulama açılmaz. */
    @Bean
    public SecretKey jwtSecretKey(JwtProperties props) {
        if (props.secret() == null || props.secret().isBlank()) {
            throw new IllegalStateException("JWT_SECRET is missing in .env");
        }
        byte[] bytes = Base64.getDecoder().decode(props.secret());
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Token üretir (imzalar). Sadece TokenService kullanıyor. */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey).algorithm(MacAlgorithm.HS256).build();
    }

    /**
     * Gelen token'ı doğrular: imza doğru mu, süresi dolmuş mu (exp), bizim ürettiğimiz mi (iss)?
     * Algoritma HS256'ya sabit: başlığında başka algoritma ("none" gibi) yazan token reddedilir.
     */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, JwtProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }

    /** Token'daki "role": "ADMIN" → Spring'in anladığı yetki "ROLE_ADMIN" (hasRole("ADMIN") ile kontrol edilir). */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    /** Şifreleri BCrypt ile hash'ler. Her hash'e rastgele "tuz" (salt) eklenir: aynı şifre → farklı hash. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
