package com.protectyou.claims.claim.dto;

import java.util.List;

public record CaseloadSummary(long openCount, long staleCount, List<ExposureView> exposure) {
}
