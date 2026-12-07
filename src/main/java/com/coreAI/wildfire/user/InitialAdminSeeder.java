package com.coreAI.wildfire.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/**
 * Uygulama açılırken bir kez çalışır: veritabanında hiç kullanıcı yoksa .env'deki bilgilerle ilk ADMIN'i oluşturur.
 * Kullanıcı varsa hiçbir şey yapmaz (.env'deki şifreyi sonradan değiştirmek mevcut ADMIN'i etkilemez).
 */
@Component
public class InitialAdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminSeeder.class);
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt 72 byte'tan sonrasını yok sayar

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final InitialAdminProperties props;

    public InitialAdminSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
                              InitialAdminProperties props) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }

        String username = props.username();
        String password = props.password();

        // Eksik veya zayıf ayar → uygulama hiç açılmasın (şifresiz bir ADMIN'le çalışmaktansa durmak güvenli)
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("ADMIN_USERNAME is missing in .env");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("ADMIN_PASSWORD in .env must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalStateException("ADMIN_PASSWORD in .env must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }

        User admin = new User(username, passwordEncoder.encode(password), Role.ADMIN);
        userRepository.save(admin);
        log.info("Created initial admin user '{}'", admin.getUsername()); // şifre asla loglanmaz
    }
}
