package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.domain.PolicyType;
import java.time.LocalDate;

public record PolicyView(String policyNumber, PolicyType type, LocalDate startDate, LocalDate endDate) {
}
