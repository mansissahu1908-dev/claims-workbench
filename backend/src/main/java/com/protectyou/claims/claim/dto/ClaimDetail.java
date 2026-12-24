package com.protectyou.claims.claim.dto;

import com.protectyou.claims.adjuster.dto.AdjusterView;
import com.protectyou.claims.claim.domain.ClaimStatus;
import com.protectyou.claims.claim.domain.PolicyType;
import com.protectyou.claims.claim.domain.Priority;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

public record ClaimDetail(Long id, String claimNumber, String claimantName, PolicyType type, String market,
        ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
        Instant reportedAt, Instant updatedAt, boolean stale,
        long version, LocalDate lossDate, String description, BigDecimal reserve, BigDecimal paid,
        AdjusterView assignee, ClaimantView claimant, PolicyView policy,
        Set<ClaimStatus> allowedTransitions) {
}
