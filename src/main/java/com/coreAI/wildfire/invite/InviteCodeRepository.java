package com.coreAI.wildfire.invite;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InviteCodeRepository extends JpaRepository<InviteCode, Long> {

    // Admin listesi: son N gün içinde oluşturulanlar, en yeni üstte
    List<InviteCode> findByCreatedAtAfterOrderByCreatedAtDesc(Instant since);

    // Kayıtta kodu kilitleyerek bul: aynı kodla aynı anda iki kayıt gelirse ikincisi birincinin işlemini bekler
    // ve kodu "kullanılmış" görür (tek kullanımlık garantisi).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InviteCode i WHERE i.codeHash = :hash")
    Optional<InviteCode> findForUpdateByCodeHash(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InviteCode i WHERE i.id = :id")
    Optional<InviteCode> findForUpdateById(@Param("id") long id);
}
