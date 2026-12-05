package org.roam.rental.common;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Error body shared by every endpoint: {@code {"error": {...}}}. */
public record ApiError(Body error) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(String code, String message, Map<String, String> fields, Object quote) {}

    public static ApiError of(String code, String message, Map<String, String> fields, Object quote) {
        return new ApiError(new Body(code, message, fields, quote));
    }
}
