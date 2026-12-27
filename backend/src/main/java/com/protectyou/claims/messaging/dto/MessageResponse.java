package com.protectyou.claims.messaging.dto;

import com.protectyou.claims.messaging.entity.RepairerMessage;
import java.time.Instant;

public record MessageResponse(Long id, Long repairerId, String repairerName, String body,
        RepairerMessage.Status status, int attempts, Instant createdAt, Instant sentAt) {
}
