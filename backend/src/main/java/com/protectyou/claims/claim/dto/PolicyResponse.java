package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.entity.PolicyType;
import java.time.LocalDate;

public record PolicyResponse(String policyNumber, PolicyType type, LocalDate startDate, LocalDate endDate) {
}
