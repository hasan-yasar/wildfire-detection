package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

/** Bizim dışımızdaki bir sistem (örn. Flask yayını) şu an cevap vermiyor → 503. */
public class ServiceUnavailableException extends ApiException {

    public ServiceUnavailableException(String publicDetail, String internalReason) {
        super(HttpStatus.SERVICE_UNAVAILABLE, publicDetail, internalReason);
    }
}
