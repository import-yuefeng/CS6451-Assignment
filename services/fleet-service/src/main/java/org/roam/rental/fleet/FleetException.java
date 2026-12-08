package org.roam.rental.fleet;

import java.util.Map;

import org.springframework.http.HttpStatus;

/** A failure the caller should see, with the same status codes as the Part 1 fleet board. */
public class FleetException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;

    public FleetException(HttpStatus status, String code, String message, Map<String, String> fields) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public Map<String, String> fields() {
        return fields;
    }

    public static FleetException invalid(String message, Map<String, String> fields) {
        return new FleetException(HttpStatus.UNPROCESSABLE_CONTENT, "validation_failed", message, fields);
    }

    public static FleetException conflict(String message) {
        return new FleetException(HttpStatus.CONFLICT, "conflict", message, null);
    }

    public static FleetException notFound(String message) {
        return new FleetException(HttpStatus.NOT_FOUND, "not_found", message, null);
    }

    public static FleetException forbidden(String message) {
        return new FleetException(HttpStatus.FORBIDDEN, "forbidden", message, null);
    }

    public static FleetException unauthenticated() {
        return new FleetException(HttpStatus.UNAUTHORIZED, "unauthenticated", "Please sign in to continue.", null);
    }
}
