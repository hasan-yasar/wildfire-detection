package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

/** İstek geçerli ama kaydın şu anki durumuyla çelişiyor → 409 (örn. alarm zaten işaretlenmiş, kullanıcı adı alınmış). */
public class ConflictException extends ApiException {

    public ConflictException(String detail) {
        super(HttpStatus.CONFLICT, detail, detail);
    }
}
