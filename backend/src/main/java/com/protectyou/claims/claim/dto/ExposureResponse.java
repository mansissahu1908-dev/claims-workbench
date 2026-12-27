package com.protectyou.claims.claim.dto;

import java.math.BigDecimal;

public record ExposureResponse(String currency, BigDecimal outstanding, long claimCount) {
}
