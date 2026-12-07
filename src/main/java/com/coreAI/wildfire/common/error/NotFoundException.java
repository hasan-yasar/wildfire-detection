package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

/** İstenen kayıt yok → 404. Mesaj genel ("Alert not found"); dosya adı gibi iç bilgi içermemeli. */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, detail, detail);
    }
}
