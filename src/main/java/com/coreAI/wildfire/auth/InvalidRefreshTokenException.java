package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.common.error.ApiException;
import org.springframework.http.HttpStatus;

/**
 * Refresh token bulunamadı, süresi dolmuş, iptal edilmiş ya da tekrar kullanılmış.
 * Dışarıya hepsi için aynı cevap gider; asıl sebep (reason) sadece iç mesajda.
 */
public class InvalidRefreshTokenException extends ApiException {

    public InvalidRefreshTokenException(String reason) {
        super(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token", reason);
    }
}
