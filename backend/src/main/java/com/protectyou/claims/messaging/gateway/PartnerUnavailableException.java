package com.protectyou.claims.messaging.gateway;

import java.time.Duration;

/** The partner was not called at all, so this does not count as a delivery attempt. */
public class PartnerUnavailableException extends RuntimeException {

    private final Duration retryAfter;

    public PartnerUnavailableException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
