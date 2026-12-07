package com.coreAI.wildfire.user;

import com.coreAI.wildfire.common.error.BadRequestException;
import com.coreAI.wildfire.common.error.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt sınırı (Türkçe harfler 2 byte sayılır)

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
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
}
