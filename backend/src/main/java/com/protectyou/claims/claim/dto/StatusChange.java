package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.domain.ClaimStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusChange(
        @NotNull ClaimStatus toStatus,
        @Size(max = 500) String reason,
        @NotNull Long expectedVersion) {
}
