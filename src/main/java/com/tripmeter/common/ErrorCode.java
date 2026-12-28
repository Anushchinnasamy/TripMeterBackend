package com.tripmeter.common;

import org.springframework.http.HttpStatus;

/**
 * Every business error the API can return. The frontend switches on {@code code},
 * never on the human-readable message.
 */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    ODOMETER_REGRESSION(HttpStatus.BAD_REQUEST),
    ODOMETER_OVERLAP(HttpStatus.BAD_REQUEST),
    INSUFFICIENT_DATA(HttpStatus.OK),
    NO_BASELINE(HttpStatus.OK),
    NEGATIVE_BASELINE(HttpStatus.OK),
    INSUFFICIENT_COHORT(HttpStatus.OK),
    NOT_CONFIGURED(HttpStatus.OK),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    ALREADY_EXISTS(HttpStatus.CONFLICT),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    STEP_UP_REQUIRED(HttpStatus.FORBIDDEN),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    UNSUPPORTED_FILE_TYPE(HttpStatus.BAD_REQUEST),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE),
    BATCH_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE),
    INVALID_VEHICLE_TYPE_FIELDS(HttpStatus.BAD_REQUEST),
    LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST),
    OTP_INVALID(HttpStatus.BAD_REQUEST),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST),
    OTP_SEND_FAILED(HttpStatus.BAD_GATEWAY),
    CONFLICT(HttpStatus.CONFLICT),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
