package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.security.TokenService;
import com.coreAI.wildfire.user.User;
import com.coreAI.wildfire.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;

    // Olmayan kullanıcılar için de BCrypt çalıştırmak üzere sahte bir hash (aşağıdaki açıklamaya bakın)
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService, RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // readOnly değil: artık refresh token kaydediliyor
    @Transactional
    public TokenResponse login(LoginRequest request) {
        String username = User.normalizeUsername(request.username());
        Optional<User> user = userRepository.findByUsername(username);

        // Kullanıcı yoksa da şifre kontrolünü (BCrypt, ~70 ms) yapıyoruz. Yapmasaydık "kullanıcı yok" cevabı
        // çok daha hızlı dönerdi ve saldırgan süreyi ölçerek hangi kullanıcı adlarının var olduğunu öğrenebilirdi
        // (timing attack / user enumeration).
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (user.isEmpty() || !passwordMatches || !user.get().isEnabled()) {
            // Üç durumda da AYNI cevap: hangisinin yanlış olduğunu söylemiyoruz.
            // Geçici: 10.4'te kendi hata sınıfımız + Problem Details gelecek.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        String refreshToken = refreshTokenService.startSession(user.get()); // bu cihaz için yeni oturum zinciri
        log.info("User '{}' logged in", username);
        return tokens(user.get(), refreshToken);
    }

    /**
     * Bilerek @Transactional DEĞİL: rotate() kendi işlemini açıyor. Burada da bir işlem olsaydı rotate onun içine
     * katılırdı ve tekrar kullanımda fırlayan hata dış işlemi geri aldırıp zincirin iptalini de silerdi.
     */
    public TokenResponse refresh(RefreshRequest request) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(request.refreshToken());
        return tokens(rotation.user(), rotation.newToken());
    }

    public void logout(RefreshRequest request) {
        refreshTokenService.logout(request.refreshToken());
    }

    private TokenResponse tokens(User user, String refreshToken) {
        TokenService.AccessToken access = tokenService.issueAccessToken(user);
        return TokenResponse.bearer(access.value(), access.expiresInSeconds(), refreshToken);
    }
}
