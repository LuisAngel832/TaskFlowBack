package com.TaskFlow.TaskFlow.exception;

import java.time.Duration;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando se supera un límite de intentos.
 * Retorna un HTTP 429 Too Many Requests.
 */
@ResponseStatus(value = HttpStatus.TOO_MANY_REQUESTS)
public class TooManyAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyAttemptsException(Duration wait) {
        this(Math.max(1, Math.ceilDiv(wait.toMillis(), 1000L)));
    }

    private TooManyAttemptsException(long retryAfterSeconds) {
        super("Demasiados intentos. Vuelve a probar en " + Math.ceilDiv(retryAfterSeconds, 60L) + " min");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
