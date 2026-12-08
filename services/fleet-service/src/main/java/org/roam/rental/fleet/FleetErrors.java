package org.roam.rental.fleet;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.web.bind.annotation.ExceptionHandler;

import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class FleetErrors {

    @ExceptionHandler(FleetException.class)

    public ResponseEntity<Map<String, Object>> fleet(FleetException error) {
        return ResponseEntity.status(error.status()).body(body(error.code(), error.getMessage(), error.fields()));
    }


    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        
        error.getBindingResult().getFieldErrors()
                .forEach(field -> fields.put(field.getField(), field.getDefaultMessage()));
     
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(body("validation_failed", "Please check the form.", fields));
    }

    private static Map<String, Object> body(String code, String message, Map<String, String> fields) {
     
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        if (fields != null && !fields.isEmpty()) {
            error.put("fields", fields);
        }
        return Map.of("error", error);
    }
}
