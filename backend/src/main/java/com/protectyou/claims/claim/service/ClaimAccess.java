package com.protectyou.claims.claim.service;

import com.protectyou.claims.claim.entity.Claim;
import com.protectyou.claims.claim.repository.ClaimRepository;
import com.protectyou.claims.common.exception.ApiException;
import org.springframework.stereotype.Component;

/**
 * The one place that decides whether an adjuster may see or change a claim: only its assignee may.
 * Another adjuster's claim is reported exactly like a missing one, so its existence is not disclosed.
 */
@Component
class ClaimAccess {

    private final ClaimRepository claims;

    ClaimAccess(ClaimRepository claims) {
        this.claims = claims;
    }

    Claim require(Long claimId, Long adjusterId) {
        return claims.findByIdAndAssigneeId(claimId, adjusterId)
                .orElseThrow(() -> ApiException.notFound("Claim", claimId));
    }

    boolean allows(Long claimId, Long adjusterId) {
        return claims.existsByIdAndAssigneeId(claimId, adjusterId);
    }
}
