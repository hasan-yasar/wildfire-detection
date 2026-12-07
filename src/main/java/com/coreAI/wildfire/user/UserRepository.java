package com.coreAI.wildfire.user;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Girişte kullanılacak (10.2). Ad önce User.normalizeUsername'den geçirilmeli
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    // Girişte satırı kilitle: aynı hesaba paralel gelen yanlış denemeler failed_attempts sayacını
    // birbirinin üzerine yazamasın (her biri bir öncekinin işlemini bekler).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.username = :username")
    Optional<User> findForUpdateByUsername(@Param("username") String username);
}
