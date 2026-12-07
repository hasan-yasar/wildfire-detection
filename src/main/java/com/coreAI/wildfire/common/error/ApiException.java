package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

/**
 * Bizim fırlattığımız bütün "beklenen" hataların atası. GlobalExceptionHandler bunları Problem Details'e çevirir.
 *
 * İki ayrı mesaj var:
 *  - publicDetail: kullanıcıya/uygulamaya giden, güvenli, genel cümle
 *  - getMessage(): sadece loglarda görünen iç sebep (örn. "token reuse"). Dışarı asla çıkmaz.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String publicDetail;

    protected ApiException(HttpStatus status, String publicDetail, String internalReason) {
        super(internalReason);
        this.status = status;
        this.publicDetail = publicDetail;
    }

    public HttpStatus getStatus() { return status; }
    public String getPublicDetail() { return publicDetail; }
}
