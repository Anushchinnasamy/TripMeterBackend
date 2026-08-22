package com.tripmeter.common;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ApiError(
        String code,
        String message,
        Instant timestamp,
        String path,
        List<FieldViolation> fieldErrors
) {

    public record FieldViolation(String field, String message) {
    }

    public static ApiError of(ErrorCode code, String message, String path) {
        return new ApiError(code.name(), message, Instant.now(), path, List.of());
    }

    public static ApiError ofFieldErrors(String path, Map<String, String> violations) {
        List<FieldViolation> list = violations.entrySet().stream()
                .map(e -> new FieldViolation(e.getKey(), e.getValue()))
                .toList();
        return new ApiError(ErrorCode.VALIDATION_ERROR.name(), "Validation failed", Instant.now(), path, list);
    }
}
