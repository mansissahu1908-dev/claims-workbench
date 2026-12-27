package com.protectyou.claims.claim.dto;

import com.protectyou.claims.claim.entity.ClaimStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusChangeRequest(
        @NotNull ClaimStatus toStatus,
        @Size(max = 500) String reason,
        @NotNull Long expectedVersion) {
}
