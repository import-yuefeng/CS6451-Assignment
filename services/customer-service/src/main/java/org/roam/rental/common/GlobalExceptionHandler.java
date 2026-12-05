package org.roam.rental.common;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Maps every exception to the error shape in docs/openapi.yaml (components.schemas.Error). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException e) {
        log.warn("{} {}: {} {}", e.status().value(), e.code(), e.getMessage(), e.fields());
        return ResponseEntity.status(e.status()).body(ApiError.of(e.code(), e.getMessage(), e.fields(), e.quote()));
    }

    /** {@code @Valid} failures. Keys are the last path segment ("driver.firstName" → "firstName"), as the UI expects. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError f : e.getBindingResult().getFieldErrors()) {
            String path = f.getField();
            String key = path.substring(path.lastIndexOf('.') + 1).replaceAll("\\[\\d+]$", "");
            fields.putIfAbsent(key, f.getDefaultMessage());
        }
        return status(HttpStatus.UNPROCESSABLE_CONTENT, "validation_failed", "Check the highlighted fields.", fields);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ApiError> missingParam(MissingServletRequestParameterException e) {
        return status(HttpStatus.UNPROCESSABLE_CONTENT, "validation_failed", "Some details are missing.",
                Map.of(e.getParameterName(), "This is required."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> badParam(MethodArgumentTypeMismatchException e) {
        return status(HttpStatus.UNPROCESSABLE_CONTENT, "validation_failed", "Some details need a look.",
                Map.of(e.getName(), "That value isn't valid."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e) {
        return status(HttpStatus.UNPROCESSABLE_CONTENT, "bad_request", "The request body couldn't be read.", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> noRoute(NoResourceFoundException e) {
        return status(HttpStatus.NOT_FOUND, "not_found", "No such endpoint", null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception e) {
        log.error("Unhandled error", e);
        return status(HttpStatus.INTERNAL_SERVER_ERROR, "internal", "Something went wrong on our side.", null);
    }

    private static ResponseEntity<ApiError> status(HttpStatus s, String code, String message, Map<String, String> fields) {
        if (s != HttpStatus.INTERNAL_SERVER_ERROR) {
            log.warn("{} {}: {} {}", s.value(), code, message, fields);
        }
        return ResponseEntity.status(s).body(ApiError.of(code, message, fields, null));
    }
}
