package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.domain.ClaimStatus;
import com.protectyou.claims.claim.domain.PolicyType;

public record ClaimFilter(Long assigneeId, ClaimStatus status, String market, PolicyType type, String q) {
}
