package com.protectyou.claims.messaging.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MessageRequest(
        @NotNull Long repairerId,
        @NotBlank @Size(max = 2000) String body,
        @NotBlank @Size(max = 64) String requestId) {
}
