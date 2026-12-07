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

    // Olmayan kullanıcılar için de BCrypt çalıştırmak üzere sahte bir hash (aşağıdaki açıklamaya bakın)
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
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

        TokenService.AccessToken token = tokenService.issueAccessToken(user.get());
        log.info("User '{}' logged in", username);
        return TokenResponse.bearer(token.value(), token.expiresInSeconds());
    }
}
