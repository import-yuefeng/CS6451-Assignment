package org.roam.rental.common;

import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * Any failure the client should see. {@link GlobalExceptionHandler} turns it into
 * {@code {"error": {"code", "message", "fields", "quote"}}} with the given status.
 *
 * <p>Conventions from docs/openapi.yaml: 422 for validation (fields keyed by request field name,
 * written for customers), 409 for business conflicts, 401 signed out, 403 wrong role or branch.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;
    private final Object quote;

    public ApiException(HttpStatus status, String code, String message, Map<String, String> fields, Object quote) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
        this.quote = quote;
    }

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null, null);
    }

    public static ApiException invalid(String message, Map<String, String> fields) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "validation_failed", message, fields, null);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "conflict", message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException notFound(String what) {
        return new ApiException(HttpStatus.NOT_FOUND, "not_found", what + " not found");
    }

    public static ApiException unauthenticated() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "unauthenticated", "Please sign in to continue.");
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "forbidden", message);
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
    public Map<String, String> fields() { return fields; }
    public Object quote() { return quote; }
}
