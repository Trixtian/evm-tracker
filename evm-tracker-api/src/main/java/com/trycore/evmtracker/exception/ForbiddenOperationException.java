package com.trycore.evmtracker.exception;

/**
 * The caller may reach the resource but not perform this operation on it.
 * Mapped to HTTP 403 by GlobalExceptionHandler.
 *
 * Distinct from answering 404: a 404 is used when revealing that the resource exists would
 * itself be a leak. Once a collaborator legitimately sees a project, there is nothing to hide,
 * so an explicit 403 is both safe and far clearer.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
