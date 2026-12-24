package com.protectyou.claims.claim.dto;

import java.time.Instant;

public record EventView(Long id, String type, String detail, String actor, Instant occurredAt) {
}
