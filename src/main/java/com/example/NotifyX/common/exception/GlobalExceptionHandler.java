
package com.example.NotifyX.common.exception;

import com.example.NotifyX.idempotency.exception.IdempotencyKeyConflictException;
import com.example.NotifyX.idempotency.exception.IdempotencyRequestInProgressException;
import com.example.NotifyX.notification.exception.NotificationNotFoundException;
import com.example.NotifyX.preference.exception.PreferenceNotFoundException;
import com.example.NotifyX.user.exception.UserAlreadyExistsException;
import com.example.NotifyX.user.exception.UserNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiError(String message) {}

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> handleBadCredentials(
            BadCredentialsException exception) {
        return buildErrorMessage(
                HttpStatus.UNAUTHORIZED,
                "Invalid client credentials"
        );
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(
            UserNotFoundException exception) {
        return buildErrorMessage(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<ApiError> handleNotificationNotFound(
            NotificationNotFoundException exception) {
        return buildErrorMessage(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(PreferenceNotFoundException.class)
    public ResponseEntity<ApiError> handlePreferenceNotFound(
            PreferenceNotFoundException exception) {
        return buildErrorMessage(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleDuplicateUser(
            UserAlreadyExistsException exception) {
        return buildErrorMessage(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDatabaseConflict(
            DataIntegrityViolationException exception) {
        return buildErrorMessage(
                HttpStatus.CONFLICT,
                "Database constraint violation"
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleInvalidRequestBody(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("Invalid request");

        return buildErrorMessage(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException exception) {
        return buildErrorMessage(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> handleMissingHeader(
            MissingRequestHeaderException exception) {
        return buildErrorMessage(
                HttpStatus.BAD_REQUEST,
                "Missing required header: " + exception.getHeaderName()
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMalformedJson(
            HttpMessageNotReadableException exception) {
        return buildErrorMessage(
                HttpStatus.BAD_REQUEST,
                "Malformed or unreadable JSON request"
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(
            IllegalArgumentException exception) {
        return buildErrorMessage(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );
    }

    @ExceptionHandler(IdempotencyKeyConflictException.class)
    public ResponseEntity<ApiError> handleIdempotencyKeyConflict(
            IdempotencyKeyConflictException exception) {
        return buildErrorMessage(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );
    }

    @ExceptionHandler(IdempotencyRequestInProgressException.class)
    public ResponseEntity<ApiError> handleIdempotencyInProgress(
            IdempotencyRequestInProgressException exception) {
        return buildErrorMessage(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );
    }

    private ResponseEntity<ApiError> buildErrorMessage(
            HttpStatus status,
            String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(message));
    }
}
