package com.protectyou.claims.claim.service;

import com.protectyou.claims.claim.dto.ClaimContext;

/** The claim module's surface for other modules: lookups and the shared timeline. */
public interface ClaimActivityService {

    void requireExists(Long claimId);

    ClaimContext context(Long claimId);

    /** Adds a timeline entry in the caller's transaction. {@code actorId} is null for system events. */
    void log(Long claimId, String type, String detail, Long actorId);

    /** Timeline entry that also marks the claim as recently worked. Refused on a CLOSED claim. */
    void logActivity(Long claimId, String type, String detail, Long actorId);
}
