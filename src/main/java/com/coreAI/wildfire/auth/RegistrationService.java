package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.common.error.BadRequestException;
import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.TooManyRequestsException;
import com.coreAI.wildfire.invite.InviteCode;
import com.coreAI.wildfire.invite.InviteService;
import com.coreAI.wildfire.security.TokenService;
import com.coreAI.wildfire.user.User;
import com.coreAI.wildfire.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Davet koduyla kayıt (15. adım): ad + soyad + kod + şifre → yeni kullanıcı (rolü koddan), otomatik giriş.
 * Hepsi TEK işlemde: kod kilitlenir, kullanıcı eklenir, kod "kullanıldı" işaretlenir, oturum açılır.
 * Bir adım bile başarısız olursa hiçbiri kalmaz (kod harcanmaz).
 */
@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt sınırı

    private final InviteService inviteService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final TokenService tokenService;
    private final LoginRateLimiter rateLimiter;

    public RegistrationService(InviteService inviteService, UserRepository userRepository,
                               PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService,
                               TokenService tokenService, LoginRateLimiter rateLimiter) {
        this.inviteService = inviteService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request, String clientIp) {
        Instant now = Instant.now();

        // Kod tahmini de bir "yanlış şifre" denemesi gibi: girişle AYNI IP sınırı (15 dk'da 20 hata)
        rateLimiter.retryAfter(clientIp, now).ifPresent(wait -> {
            throw new TooManyRequestsException(wait, "ip rate limit (register)");
        });
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }

        InviteCode invite = inviteService.lockActive(request.inviteCode()).orElseThrow(() -> {
            rateLimiter.recordFailure(clientIp, now);
            // Yok / süresi dolmuş / kullanılmış / iptal: hepsine aynı cevap (hangi kodların var olduğu öğrenilmesin)
            return new BadRequestException("Invite code is invalid, expired or already used");
        });

        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();
        String username = uniqueUsername(UsernameGenerator.base(firstName, lastName));
        User user = new User(username, passwordEncoder.encode(request.password()), invite.getRole(), firstName, lastName);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Aynı adla aynı anda iki kayıt (çok nadir): ikincisi tekrar denesin, kod harcanmadı (işlem geri alınır)
            throw new ConflictException("Please try again");
        }
        invite.markUsed(username, now);

        String refreshToken = refreshTokenService.startSession(user);
        TokenService.AccessToken access = tokenService.issueAccessToken(user);
        log.info("User '{}' ({}) registered with invite …{} from {}", username, user.getRole(), invite.getCodeHint(), invite.getCreatedBy());
        return new RegisterResponse(username, user.getRole().name(), access.value(), "Bearer",
                access.expiresInSeconds(), refreshToken);
    }

    /** ali.yilmaz alınmışsa ali.yilmaz2, ali.yilmaz3… */
    private String uniqueUsername(String base) {
        if (!userRepository.existsByUsername(base)) {
            return base;
        }
        for (int n = 2; ; n++) {
            String candidate = base + n;
            if (!userRepository.existsByUsername(candidate)) {
                return candidate;
            }
        }
    }
}
