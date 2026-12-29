package com.protectyou.claims.claim.service;

import com.protectyou.claims.claim.dto.ClaimContext;

/** The claim module's surface for other modules: lookups and the shared timeline. */
public interface ClaimActivityService {

    /** Fails as "not found" unless the claim exists and is assigned to this adjuster. */
    void requireAccess(Long claimId, Long adjusterId);

    /** For resources addressed by their own id, which must report themselves as missing. */
    boolean canAccess(Long claimId, Long adjusterId);

    /** Also requires access. */
    ClaimContext context(Long claimId, Long adjusterId);

    /** Adds a timeline entry in the caller's transaction. {@code actorId} is null for system events. */
    void log(Long claimId, String type, String detail, Long actorId);

    /** Timeline entry that also marks the claim as recently worked. Refused on a CLOSED claim. */
    void logActivity(Long claimId, String type, String detail, Long actorId);
}
