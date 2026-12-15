package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.common.OneTimeCode;
import com.coreAI.wildfire.common.error.BadRequestException;
import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.common.error.TooManyRequestsException;
import com.coreAI.wildfire.security.ActiveUserCheck;
import com.coreAI.wildfire.security.TokenService;
import com.coreAI.wildfire.user.User;
import com.coreAI.wildfire.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * "Şifremi unuttum" (16. adım, Hasan'ın kararı: e-posta yok, kodu admin üretir). Kullanıcının kim olduğunu admin
 * doğrular ve kodu ona iletir; yeni şifreyi sadece kullanıcı belirler, admin hiç görmez.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt sınırı

    private final PasswordResetCodeRepository codeRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final TokenService tokenService;
    private final LoginRateLimiter rateLimiter;
    private final ActiveUserCheck activeUserCheck;
    private final Duration ttl;

    public PasswordResetService(PasswordResetCodeRepository codeRepository, UserRepository userRepository,
                                PasswordEncoder passwordEncoder, RefreshTokenRepository refreshTokenRepository,
                                RefreshTokenService refreshTokenService, TokenService tokenService,
                                LoginRateLimiter rateLimiter, ActiveUserCheck activeUserCheck,
                                @Value("${password-reset.ttl:1h}") Duration ttl) {
        this.codeRepository = codeRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.activeUserCheck = activeUserCheck;
        this.ttl = ttl;
    }

    /** Admin: kullanıcı için kod üretir. Önceki kodu varsa geçersiz olur. Eski şifre, kod kullanılana kadar çalışır. */
    @Transactional
    public ResetCodeResponse createCode(long userId, String admin) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        if (user.getUsername().equals(admin)) {
            // Açık bırakılmış bir admin telefonu, eski şifre sorulmadan hesabı ele geçirmeye yetmesin
            throw new BadRequestException("Use change password for your own account");
        }
        if (!user.isEnabled()) {
            throw new ConflictException("Activate the account first");
        }
        String code = OneTimeCode.random();
        Instant now = Instant.now();
        // Anahtar user_id: kayıt varsa üzerine yazılır
        codeRepository.save(new PasswordResetCode(user.getId(), OneTimeCode.hash(code), admin, now, now.plus(ttl)));
        log.info("Password reset code for '{}' created by '{}'", user.getUsername(), admin); // kodun kendisi yazılmaz
        return new ResetCodeResponse(user.getUsername(), OneTimeCode.format(code), now.plus(ttl));
    }

    /** Kullanıcı: kodla yeni şifre belirler ve giriş yapmış olur. Diğer bütün oturumları kapanır, hesap kilidi kalkar. */
    @Transactional
    public TokenResponse reset(ResetPasswordRequest request, String clientIp) {
        Instant now = Instant.now();
        // Kod tahmini de bir "yanlış şifre" denemesi gibi: girişle AYNI IP sınırı
        rateLimiter.retryAfter(clientIp, now).ifPresent(wait -> {
            throw new TooManyRequestsException(wait, "ip rate limit (password reset)");
        });
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }

        String username = User.normalizeUsername(request.username());
        PasswordResetCode code = codeRepository
                .findForUpdateByCodeHash(OneTimeCode.hash(OneTimeCode.normalize(request.code())))
                .filter(c -> !c.isExpired(now))
                .orElseThrow(() -> invalidCode(clientIp, now));
        User user = userRepository.findForUpdateByUsername(username)
                .filter(u -> u.getId().equals(code.getUserId()) && u.isEnabled())
                .orElseThrow(() -> invalidCode(clientIp, now));

        user.changePassword(passwordEncoder.encode(request.newPassword()), now);
        codeRepository.delete(code); // tek kullanımlık
        int revoked = refreshTokenRepository.revokeAllForUser(user.getId(), now);
        String refreshToken = refreshTokenService.startSession(user);
        activeUserCheck.evictAfterCommit(username);
        log.info("User '{}' reset their password with a code from '{}' ({} session token(s) revoked)",
                username, code.getCreatedBy(), revoked);

        TokenService.AccessToken access = tokenService.issueAccessToken(user);
        return TokenResponse.bearer(access.value(), access.expiresInSeconds(), refreshToken);
    }

    /** Kod yok / süresi dolmuş / başkasının / hesap kapalı: hepsine aynı cevap (hangisi olduğu öğrenilmesin) */
    private BadRequestException invalidCode(String clientIp, Instant now) {
        rateLimiter.recordFailure(clientIp, now);
        return new BadRequestException("Username or reset code is invalid, or the code has expired");
    }
}
