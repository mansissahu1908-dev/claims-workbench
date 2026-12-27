package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.entity.PolicyType;

public record ClaimFilter(Long assigneeId, ClaimStatus status, String market, PolicyType type, String q) {
}
