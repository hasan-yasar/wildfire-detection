package com.coreAI.wildfire.auth;

import com.coreAI.wildfire.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Kullanıcı yok, şifre yanlış ya da hesap kapalı → hepsi için aynı 401 cevabı. */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Invalid username or password", "invalid credentials");
    }
}
