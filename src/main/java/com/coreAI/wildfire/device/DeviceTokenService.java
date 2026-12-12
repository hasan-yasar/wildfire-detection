package com.coreAI.wildfire.device;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * Telefonların FCM token'larını kaydeder ve siler.
 * Kullanıcı adı her zaman JWT'den gelir (controller), istek gövdesinden değil.
 */
@Service
public class DeviceTokenService {

    private static final Logger log = LoggerFactory.getLogger(DeviceTokenService.class);

    private final DeviceTokenRepository repository;

    public DeviceTokenService(DeviceTokenRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void register(String username, String token) {
        int rows = repository.upsert(username, token);
        // Token'ın tamamını loglamıyoruz; hangi cihaz olduğunu ayırt etmeye ilk 8 karakter yeter
        log.info("Device token {}… registered for {} (rows={})", preview(token), username, rows);
    }

    @Transactional
    public void unregister(String username, String token) {
        int rows = repository.deleteByTokenAndUsername(token, username);
        log.info("Device token {}… unregistered for {} (rows={})", preview(token), username, rows);
    }

    @Transactional(readOnly = true)
    public List<String> findRecipientTokens() {
        return repository.findAllActiveTokens();
    }

    /** FCM'in reddettiği token'lar: uygulama silinmiş ya da token bozuk. Bir daha denemeyelim. */
    @Transactional
    public void removeInvalid(Collection<String> tokens) {
        if (tokens.isEmpty()) {
            return;
        }
        int rows = repository.deleteByTokenIn(tokens);
        log.info("Removed {} invalid device token(s)", rows);
    }

    private static String preview(String token) {
        return token.substring(0, Math.min(8, token.length()));
    }
}
