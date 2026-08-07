package com.trycore.evmtracker.exception;

/** Thrown when a uniqueness rule would be broken. Mapped to HTTP 409 by GlobalExceptionHandler. */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
