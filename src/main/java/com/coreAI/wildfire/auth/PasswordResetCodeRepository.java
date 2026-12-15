package com.coreAI.wildfire.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    // FOR UPDATE: aynı kod aynı anda iki kez gelirse ikincisi bekler, sonra kodu bulamaz (tek kullanımlık)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM PasswordResetCode c WHERE c.codeHash = :codeHash")
    Optional<PasswordResetCode> findForUpdateByCodeHash(@Param("codeHash") String codeHash);

    @Modifying
    @Query("DELETE FROM PasswordResetCode c WHERE c.userId = :userId")
    void deleteForUser(@Param("userId") long userId);
}
