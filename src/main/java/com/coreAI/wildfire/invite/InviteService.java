package com.coreAI.wildfire.invite;

import com.coreAI.wildfire.common.error.ConflictException;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.user.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Davet kodları (15. adım). Kod biçimi: "K7QM-2XPA" — 8 karakter, karışan harfler yok (0/O, 1/I/L).
 * 31 karakterlik alfabe → 31^8 ≈ 850 milyar ihtimal; kayıt denemeleri IP başına sınırlı olduğu için tahmin edilemez.
 */
@Service
public class InviteService {

    private static final Logger log = LoggerFactory.getLogger(InviteService.class);
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final Duration LIST_WINDOW = Duration.ofDays(30); // listede son 30 günün kodları
    private static final SecureRandom RANDOM = new SecureRandom();

    private final InviteCodeRepository inviteCodeRepository;
    private final Duration ttl;

    public InviteService(InviteCodeRepository inviteCodeRepository, @Value("${invite.ttl:7d}") Duration ttl) {
        this.inviteCodeRepository = inviteCodeRepository;
        this.ttl = ttl;
    }

    @Transactional
    public InviteCreatedResponse create(Role role, String createdBy) {
        String code = randomCode();
        Instant now = Instant.now();
        InviteCode invite = new InviteCode(hash(code), code.substring(CODE_LENGTH - 4), role, createdBy, now, now.plus(ttl));
        inviteCodeRepository.save(invite);
        // Kodun kendisi log'a yazılmaz (log'u okuyan biri kayıt olamasın); sadece ipucu
        log.info("Invite …{} ({}) created by '{}', expires {}", invite.getCodeHint(), role, createdBy, invite.getExpiresAt());
        return new InviteCreatedResponse(invite.getId(), format(code), role, invite.getExpiresAt());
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
        String code = normalize(rawCode);
        if (code.length() != CODE_LENGTH) {
            return Optional.empty();
        }
        return inviteCodeRepository.findForUpdateByCodeHash(hash(code))
                .filter(i -> i.status(Instant.now()) == InviteStatus.ACTIVE);
    }

    /** Kullanıcının yazdığı kodu karşılaştırılabilir hale getirir: büyük harf, tire/boşluk atılır ("k7qm 2xpa" → "K7QM2XPA") */
    static String normalize(String input) {
        return input.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }

    static String hash(String normalizedCode) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalizedCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e); // her JVM'de var, olmaz
        }
    }

    private static String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** "K7QM2XPA" → "K7QM-2XPA" (okuması ve söylemesi kolay) */
    private static String format(String code) {
        return code.substring(0, 4) + "-" + code.substring(4);
    }
}
