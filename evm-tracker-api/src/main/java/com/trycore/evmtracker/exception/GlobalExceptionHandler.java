package com.trycore.evmtracker.exception;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 * Translates exceptions into the ApiErrorResponseDTO contract.
 * Internal detail is logged server-side and never serialised to the client.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String VALIDATION_FAILED_MESSAGE = "One or more fields failed validation";
    private static final String MALFORMED_BODY_MESSAGE = "Request body is missing or malformed";
    private static final String TYPE_MISMATCH_TEMPLATE = "Parameter '%s' has an invalid value";
    private static final String UNEXPECTED_ERROR_MESSAGE = "An unexpected error occurred";

    // Authentication and authorization failures are produced by the security filter chain and
    // rendered by SecurityErrorResponder; rethrowing keeps this advice from swallowing them.
    @ExceptionHandler({AuthenticationException.class, AccessDeniedException.class})
    public void rethrowSecurityException(RuntimeException exception) {
        throw exception;
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleEntityNotFound(EntityNotFoundException exception,
                                                                    HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleValidationErrors(MethodArgumentNotValidException exception,
                                                                       HttpServletRequest request) {
        // LinkedHashMap keeps the field order stable, which makes API responses diffable in tests.
        Map<String, String> fieldViolations = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            fieldViolations.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return build(HttpStatus.BAD_REQUEST, VALIDATION_FAILED_MESSAGE, request, fieldViolations);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleInvalidCredentials(InvalidCredentialsException exception,
                                                                        HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, exception.getMessage(), request, null);
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleForbiddenOperation(ForbiddenOperationException exception,
                                                                         HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, exception.getMessage(), request, null);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleDuplicateResource(DuplicateResourceException exception,
                                                                        HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, exception.getMessage(), request, null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleUnreadableBody(HttpMessageNotReadableException exception,
                                                                     HttpServletRequest request) {
        // The parser message can leak class names, so a fixed message is returned instead.
        log.warn("Unreadable request body on {}: {}", request.getRequestURI(), exception.getMessage());
        return build(HttpStatus.BAD_REQUEST, MALFORMED_BODY_MESSAGE, request, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponseDTO> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                                   HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, TYPE_MISMATCH_TEMPLATE.formatted(exception.getName()), request, null);
    }

    /** Last line of defence: guarantees no stack trace ever reaches the client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponseDTO> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unhandled exception on {}", request.getRequestURI(), exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE, request, null);
    }

    private ResponseEntity<ApiErrorResponseDTO> build(HttpStatus status,
                                                      String message,
                                                      HttpServletRequest request,
                                                      Map<String, String> fieldViolations) {
        ApiErrorResponseDTO body = ApiErrorResponseDTO.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .path(request.getRequestURI())
                .errors(fieldViolations)
                .build();
        return ResponseEntity.status(status).body(body);
    }
}
