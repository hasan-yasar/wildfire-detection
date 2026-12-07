package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

/** @Valid'in yakalayamadığı girdi hataları → 400. */
public class BadRequestException extends ApiException {

    public BadRequestException(String detail) {
        super(HttpStatus.BAD_REQUEST, detail, detail);
    }
}
