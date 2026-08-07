package com.trycore.evmtracker.exception;

/**
 * A login attempt failed. Mapped to HTTP 401 by GlobalExceptionHandler.
 *
 * Deliberately distinct from Spring Security's AuthenticationException: those bubble up to the
 * generic entry point, whose message ("authentication is required") describes a missing token,
 * not a wrong password. Owning the login failure here keeps both messages accurate.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
