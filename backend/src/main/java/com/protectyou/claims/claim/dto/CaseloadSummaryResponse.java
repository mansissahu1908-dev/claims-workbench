package com.protectyou.claims.claim.dto;

import java.util.List;

public record CaseloadSummaryResponse(long openCount, long staleCount, List<ExposureResponse> exposure) {
}
