package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.common.OneTimeCode;
import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.user.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Davet kodları (15. adım). Kod biçimi ve hash: {@link OneTimeCode}.
 */
@Service
public class InviteService {

    private static final Logger log = LoggerFactory.getLogger(InviteService.class);
    private static final Duration LIST_WINDOW = Duration.ofDays(30); // listede son 30 günün kodları

    private final InviteCodeRepository inviteCodeRepository;
    private final Duration ttl;

    public InviteService(InviteCodeRepository inviteCodeRepository, @Value("${invite.ttl:7d}") Duration ttl) {
        this.inviteCodeRepository = inviteCodeRepository;
        this.ttl = ttl;
    }

    @Transactional
    public InviteCreatedResponse create(Role role, String createdBy) {
        String code = OneTimeCode.random();
        Instant now = Instant.now();
        InviteCode invite = new InviteCode(OneTimeCode.hash(code), code.substring(OneTimeCode.LENGTH - 4), role, createdBy, now, now.plus(ttl));
        inviteCodeRepository.save(invite);
        // Kodun kendisi log'a yazılmaz (log'u okuyan biri kayıt olamasın); sadece ipucu
        log.info("Invite …{} ({}) created by '{}', expires {}", invite.getCodeHint(), role, createdBy, invite.getExpiresAt());
        return new InviteCreatedResponse(invite.getId(), OneTimeCode.format(code), role, invite.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public List<InviteResponse> list() {
        Instant now = Instant.now();
        return inviteCodeRepository.findByCreatedAtAfterOrderByCreatedAtDesc(now.minus(LIST_WINDOW)).stream()
                .map(i -> InviteResponse.from(i, now))
                .toList();
    }

    /** Admin iptali. Kullanılmış kod iptal edilemez (409); zaten iptal/süresi dolmuşsa sessizce aynı kalır. */
    @Transactional
    public void revoke(long id, String revokedBy) {
        InviteCode invite = inviteCodeRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Invite not found"));
        Instant now = Instant.now();
        switch (invite.status(now)) {
            case USED -> throw new ConflictException("Invite has already been used by " + invite.getUsedBy());
            case ACTIVE -> {
                invite.revoke(now);
                log.info("Invite …{} revoked by '{}'", invite.getCodeHint(), revokedBy);
            }
            default -> { } // EXPIRED / REVOKED: yapılacak bir şey yok
        }
    }

    /**
     * Kayıtta: kod geçerliyse (ACTIVE) satırı kilitli olarak döner, değilse boş. Çağıran aynı işlem içinde
     * kullanıcıyı oluşturup {@link InviteCode#markUsed} çağırır. Kilit işlem bitene kadar sürer → kod iki kez kullanılamaz.
     */
    @Transactional(propagation = Propagation.MANDATORY) // tek başına çağrılırsa kilit hemen bırakılırdı: hata ver
    public Optional<InviteCode> lockActive(String rawCode) {
        String code = OneTimeCode.normalize(rawCode);
        if (code.length() != OneTimeCode.LENGTH) {
            return Optional.empty();
        }
        return inviteCodeRepository.findForUpdateByCodeHash(OneTimeCode.hash(code))
                .filter(i -> i.status(Instant.now()) == InviteStatus.ACTIVE);
    }
}
