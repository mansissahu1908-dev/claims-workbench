package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.entity.PolicyType;
import com.protectyou.claims.claim.entity.Priority;
import java.math.BigDecimal;
import java.time.Instant;

public record ClaimSummaryResponse(Long id, String claimNumber, String claimantName, PolicyType type, String market,
        ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
        Instant reportedAt, Instant updatedAt, boolean stale) {
}
