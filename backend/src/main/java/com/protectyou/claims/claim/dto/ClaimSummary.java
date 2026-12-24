package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.domain.ClaimStatus;
import com.protectyou.claims.claim.domain.PolicyType;
import com.protectyou.claims.claim.domain.Priority;
import java.math.BigDecimal;
import java.time.Instant;

public record ClaimSummary(Long id, String claimNumber, String claimantName, PolicyType type, String market,
        ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
        Instant reportedAt, Instant updatedAt, boolean stale) {
}
