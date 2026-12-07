package com.coreAI.wildfire.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Girişte kullanılacak (10.2). Ad önce User.normalizeUsername'den geçirilmeli
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);
}
