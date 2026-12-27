package com.protectyou.claims.claim.dto;

import com.protectyou.claims.adjuster.dto.AdjusterResponse;
import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.entity.PolicyType;
import com.protectyou.claims.claim.entity.Priority;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

public record ClaimDetailResponse(Long id, String claimNumber, String claimantName, PolicyType type, String market,
        ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
        Instant reportedAt, Instant updatedAt, boolean stale,
        long version, LocalDate lossDate, String description, BigDecimal reserve, BigDecimal paid,
        AdjusterResponse assignee, ClaimantResponse claimant, PolicyResponse policy,
        Set<ClaimStatus> allowedTransitions) {
}
