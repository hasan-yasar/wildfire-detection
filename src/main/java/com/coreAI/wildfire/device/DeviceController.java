package com.coreAI.wildfire.device;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Telefonun FCM token'ını kaydetme/silme. İkisi de giriş ister (SecurityConfig: anyRequest().authenticated()).
 * Token kime ait? → JWT'deki kullanıcı (sub). Gövdede kullanıcı adı yok; kimse başkası adına kayıt yapamaz.
 */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceTokenService service;

    public DeviceController(DeviceTokenService service) {
        this.service = service;
    }

    // PUT /api/devices {"token": "..."} → 204. Idempotent: telefon her açılışta tekrar gönderebilir.
    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@Valid @RequestBody DeviceTokenRequest request, @AuthenticationPrincipal Jwt jwt) {
        service.register(jwt.getSubject(), request.token());
    }

    // DELETE /api/devices {"token": "..."} → 204 (çıkışta). Token bulunamasa da 204: zaten silinmiş demektir.
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(@Valid @RequestBody DeviceTokenRequest request, @AuthenticationPrincipal Jwt jwt) {
        service.unregister(jwt.getSubject(), request.token());
    }
}
