package com.protectyou.claims.claim.entity;

import java.util.EnumSet;
import java.util.Set;

public enum ClaimStatus {
    NEW, UNDER_REVIEW, AWAITING_INFO, APPROVED, REJECTED, CLOSED;

    public Set<ClaimStatus> allowedNext() {
        return switch (this) {
            case NEW -> EnumSet.of(UNDER_REVIEW);
            case UNDER_REVIEW -> EnumSet.of(AWAITING_INFO, APPROVED, REJECTED);
            case AWAITING_INFO -> EnumSet.of(UNDER_REVIEW, REJECTED);
            case APPROVED, REJECTED -> EnumSet.of(CLOSED, UNDER_REVIEW);
            case CLOSED -> EnumSet.of(UNDER_REVIEW);
        };
    }

    public boolean isOpen() {
        return this != CLOSED && this != REJECTED;
    }
}
