package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.common.error.BadRequestException;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.common.error.TooManyRequestsException;
import com.coreAI.wildfire.security.ActiveUserCheck;
import com.coreAI.wildfire.security.TokenService;
import com.coreAI.wildfire.user.User;
import com.coreAI.wildfire.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;
    private final LoginRateLimiter loginRateLimiter;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ActiveUserCheck activeUserCheck;

    private static final int MAX_PASSWORD_BYTES = 72;                  // BCrypt sınırı
    private static final int LOCK_THRESHOLD = 5;                       // kaçıncı yanlışta kilit başlar
    private static final Duration MAX_LOCK = Duration.ofMinutes(15);   // en uzun kilit

    // Olmayan kullanıcılar için de BCrypt çalıştırmak üzere sahte bir hash (aşağıdaki açıklamaya bakın)
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService, RefreshTokenService refreshTokenService,
                       LoginRateLimiter loginRateLimiter, RefreshTokenRepository refreshTokenRepository,
                       ActiveUserCheck activeUserCheck) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.loginRateLimiter = loginRateLimiter;
        this.refreshTokenRepository = refreshTokenRepository;
        this.activeUserCheck = activeUserCheck;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * noRollbackFor: yanlış şifrede InvalidCredentialsException fırlıyor. Normalde bu, işlemi geri alırdı ve
     * artırdığımız failed_attempts sayacı / koyduğumuz kilit de geri alınırdı → koruma hiç çalışmazdı.
     * (10.3'teki refresh token iptaliyle aynı durum.)
     */
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public TokenResponse login(LoginRequest request, String clientIp) {
        Instant now = Instant.now();

        // 1) IP sınırı: bu adresten son 15 dakikada çok fazla yanlış deneme geldiyse şifreye hiç bakma
        loginRateLimiter.retryAfter(clientIp, now).ifPresent(wait -> {
            throw new TooManyRequestsException(wait, "ip rate limit");
        });

        String username = User.normalizeUsername(request.username());
        // FOR UPDATE: aynı hesaba paralel denemeler sayacı birbirinin üzerine yazamasın
        Optional<User> user = userRepository.findForUpdateByUsername(username);

        // 2) Hesap kilitli: şifre doğru olsa bile kontrol etmiyoruz (yoksa kilit varken tahmin devam ederdi)
        if (user.isPresent() && user.get().isLocked(now)) {
            throw new TooManyRequestsException(Duration.between(now, user.get().getLockedUntil()), "account locked");
        }

        // Kullanıcı yoksa da şifre kontrolünü (BCrypt, ~70 ms) yapıyoruz. Yapmasaydık "kullanıcı yok" cevabı
        // çok daha hızlı dönerdi ve saldırgan süreyi ölçerek hangi kullanıcı adlarının var olduğunu öğrenebilirdi
        // (timing attack / user enumeration).
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (user.isEmpty() || !passwordMatches || !user.get().isEnabled()) {
            loginRateLimiter.recordFailure(clientIp, now);
            if (user.isPresent() && !passwordMatches) {
                registerFailure(user.get(), now);
            }
            // Hepsinde AYNI cevap: hangisinin yanlış olduğunu söylemiyoruz.
            throw new InvalidCredentialsException();
        }

        user.get().recordSuccessfulLogin(); // sayaç ve kilit sıfırlanır
        String refreshToken = refreshTokenService.startSession(user.get()); // bu cihaz için yeni oturum zinciri
        log.info("User '{}' logged in", username);
        return tokens(user.get(), refreshToken);
    }

    /**
     * Artan kilit (Hasan'ın kararı, 10.6): 5. yanlışta 1 dk, sonra her yanlışta iki katı (2, 4, 8 dk), en fazla 15 dk.
     * Sert bir kilit (örn. 1 saat) saldırganın operatörü yangın anında dışarıda bırakmasına izin verirdi (lockout DoS).
     */
    private void registerFailure(User user, Instant now) {
        int failures = user.recordFailedLogin();
        if (failures >= LOCK_THRESHOLD) {
            int doublings = Math.min(failures - LOCK_THRESHOLD, 4); // 2^4 = 16 > 15, daha fazlasına gerek yok
            Duration lock = Duration.ofMinutes(1L << doublings);    // 1, 2, 4, 8, 16
            if (lock.compareTo(MAX_LOCK) > 0) {
                lock = MAX_LOCK;
            }
            user.lockUntil(now.plus(lock));
            log.warn("Account '{}' locked for {} min after {} failed attempts",
                    user.getUsername(), lock.toMinutes(), failures);
        }
    }

    /**
     * Bilerek @Transactional DEĞİL: rotate() kendi işlemini açıyor. Burada da bir işlem olsaydı rotate onun içine
     * katılırdı ve tekrar kullanımda fırlayan hata dış işlemi geri aldırıp zincirin iptalini de silerdi.
     */
    public TokenResponse refresh(RefreshRequest request) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(request.refreshToken());
        return tokens(rotation.user(), rotation.newToken());
    }

    /**
     * Giriş yapmış kullanıcı şifresini değiştirir (16. adım). Bütün cihazlardaki oturumlar kapanır;
     * bu cihaz için yeni token çifti döner, yani değiştiren kişi içeride kalır.
     *
     * Eski şifre soruluyor: telefonu açık bulan biri hesabı ele geçiremesin. Yanlış denemeler girişteki
     * sayaca işlenir (noRollbackFor: yoksa 400 fırlatılırken sayaç geri alınırdı).
     * Yanlışsa 401 DEĞİL 400: token geçerli; 401 görseydi uygulama token yenilemeye çalışırdı.
     */
    @Transactional(noRollbackFor = BadRequestException.class)
    public TokenResponse changePassword(String username, ChangePasswordRequest request) {
        Instant now = Instant.now();
        User user = userRepository.findForUpdateByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (user.isLocked(now)) {
            throw new TooManyRequestsException(Duration.between(now, user.getLockedUntil()), "account locked");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            registerFailure(user, now);
            throw new BadRequestException("Current password is incorrect");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BadRequestException("New password must be different from the current one");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }

        user.changePassword(passwordEncoder.encode(request.newPassword()), now);
        int revoked = refreshTokenRepository.revokeAllForUser(user.getId(), now);
        String refreshToken = refreshTokenService.startSession(user);
        evictAfterCommit(username);
        log.info("User '{}' changed their password ({} session token(s) revoked)", username, revoked);
        return tokens(user, refreshToken);
    }

    /** COMMIT'ten önce silinseydi araya giren bir istek eski bilgiyi veritabanından okuyup 60 sn daha saklayabilirdi. */
    private void evictAfterCommit(String username) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                activeUserCheck.evict(username);
            }
        });
    }

    public void logout(RefreshRequest request) {
        refreshTokenService.logout(request.refreshToken());
    }

    private TokenResponse tokens(User user, String refreshToken) {
        TokenService.AccessToken access = tokenService.issueAccessToken(user);
        return TokenResponse.bearer(access.value(), access.expiresInSeconds(), refreshToken);
    }
}
