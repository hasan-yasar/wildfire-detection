package com.coreAI.wildfire.common.error;

import org.springframework.http.HttpStatus;

import java.time.Duration;

/** Çok fazla istek/deneme → 429 + Retry-After başlığı (örn. hesap kilitli, IP sınırı aşıldı). */
public class TooManyRequestsException extends ApiException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(Duration retryAfter, String internalReason) {
        super(HttpStatus.TOO_MANY_REQUESTS, message(retryAfter), internalReason);
        this.retryAfterSeconds = Math.max(1, retryAfter.toSeconds());
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    // "try again in 1 minute" / "in 4 minutes" (yukarı yuvarlanır: 61 sn → 2 dakika)
    private static String message(Duration retryAfter) {
        long minutes = Math.max(1, (retryAfter.toSeconds() + 59) / 60);
        return "Too many failed attempts, try again in " + minutes + (minutes == 1 ? " minute" : " minutes");
    }
}
