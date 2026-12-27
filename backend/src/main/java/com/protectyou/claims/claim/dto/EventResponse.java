package com.protectyou.claims.claim.dto;

import java.time.Instant;

public record EventResponse(Long id, String type, String detail, String actor, Instant occurredAt) {
}
