package com.protectyou.claims.claim.dto;

import java.math.BigDecimal;

public record ExposureView(String currency, BigDecimal outstanding, long claimCount) {
}
