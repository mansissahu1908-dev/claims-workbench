package com.protectyou.claims.claim.dto;

/** What other features may know about a claim, instead of the entity. */
public record ClaimContext(boolean closed, String market) {
}
