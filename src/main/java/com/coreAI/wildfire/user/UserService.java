package com.coreAI.wildfire.user;

import com.coreAI.wildfire.common.error.BadRequestException;
import com.coreAI.wildfire.auth.RefreshTokenRepository;
import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.security.ActiveUserCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt sınırı (Türkçe harfler 2 byte sayılır)

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ActiveUserCheck activeUserCheck;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       RefreshTokenRepository refreshTokenRepository, ActiveUserCheck activeUserCheck) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.activeUserCheck = activeUserCheck;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request, String createdBy) {
        // @Size karakter sayar; BCrypt byte sayar. "ş" 1 karakter ama 2 byte.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }
        String username = User.normalizeUsername(request.username());
        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("Username is already taken");
        }

        User user = new User(username, passwordEncoder.encode(request.password()), request.role());
        try {
            // İki ADMIN aynı anda aynı adı eklerse yukarıdaki kontrolü ikisi de geçebilir;
            // veritabanındaki UNIQUE kısıtı ikincisini durdurur → onu da 409'a çeviriyoruz.
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Username is already taken");
        }

        log.info("User '{}' ({}) created by '{}'", user.getUsername(), user.getRole(), createdBy);
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userRepository.findAll(Sort.by("id")).stream().map(UserResponse::from).toList();
    }

    /**
     * Hesabı aç/kapat (15. adım). Kapatınca bütün oturumları iptal edilir ve önbellek temizlenir:
     * telefonu bir sonraki istekte 401 alır, token yenileyemez → giriş ekranı. Bildirimler zaten sadece
     * etkin kullanıcılara gidiyor. Admin kendini kapatamaz (kendini dışarıda bırakmasın).
     *
     * Not: "son admin kapatılamaz" kontrolüne gerek yok: işlemi yapan kişi kendisi etkin bir ADMIN ve
     * kendini kapatamıyor → her zaman en az bir etkin admin kalır.
     */
    @Transactional
    public UserResponse setEnabled(long id, boolean enabled, String actor) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (user.getUsername().equals(actor)) {
            throw new BadRequestException("You cannot change your own account");
        }
        if (user.isEnabled() != enabled) {
            user.setEnabled(enabled);
            if (!enabled) {
                int revoked = refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
                log.info("User '{}' disabled by '{}' ({} session token(s) revoked)", user.getUsername(), actor, revoked);
            } else {
                log.info("User '{}' enabled by '{}'", user.getUsername(), actor);
            }
            activeUserCheck.evict(user.getUsername());
        }
        return UserResponse.from(user);
    }

    /**
     * Kalıcı silme (Hasan'ın kararı). Oturumları ve cihaz kayıtları veritabanında ON DELETE CASCADE ile gider;
     * işaretlediği alarmlardaki "handled by" yazısı metin olduğu için kalır (geçmiş bozulmaz).
     */
    @Transactional
    public void delete(long id, String actor) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (user.getUsername().equals(actor)) {
            throw new BadRequestException("You cannot delete your own account");
        }
        userRepository.delete(user);
        userRepository.flush(); // silme şimdi çalışsın: hata olursa cevaptan önce görülsün
        activeUserCheck.evict(user.getUsername());
        log.info("User '{}' ({}) deleted by '{}'", user.getUsername(), user.getRole(), actor);
    }
}
