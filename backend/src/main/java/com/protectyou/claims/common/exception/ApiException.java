package com.protectyou.claims.common.exception;

import org.springframework.http.HttpStatus;

/** A failure the client is expected to handle; {@code code} is part of the API contract. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException notFound(String what, Object id) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " " + id + " not found");
    }

    public static ApiException rule(String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "RULE_VIOLATION", message);
    }

    public static ApiException staleClaim() {
        return new ApiException(HttpStatus.CONFLICT, "STALE_CLAIM",
                "The claim was changed by someone else. Reload and try again.");
    }

    public static ApiException duplicateRequest() {
        return new ApiException(HttpStatus.CONFLICT, "DUPLICATE_REQUEST",
                "This requestId was already used for a different request.");
    }

    public static ApiException unknownAdjuster() {
        return new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_ADJUSTER",
                "The signed-in adjuster no longer exists. Sign in again.");
    }

    public static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", message);
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
