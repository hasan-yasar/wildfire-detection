package com.coreAI.wildfire.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Refresh token bulunamadı, süresi dolmuş, iptal edilmiş ya da tekrar kullanılmış.
 * Dışarıya hepsi için aynı cevap gider (401); sebebi sadece logda.
 * @ResponseStatus geçici: 10.4'te global hata yönetimine (Problem Details) taşınacak.
 */
@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException(String reason) {
        super(reason);
    }
}
