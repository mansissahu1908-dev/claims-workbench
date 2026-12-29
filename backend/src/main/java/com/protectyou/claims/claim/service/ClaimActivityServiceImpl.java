package com.protectyou.claims.claim.service;

import com.protectyou.claims.adjuster.entity.Adjuster;
import com.protectyou.claims.adjuster.service.AdjusterService;
import com.protectyou.claims.claim.entity.Claim;
import com.protectyou.claims.claim.entity.ClaimEvent;
import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.dto.ClaimContext;
import com.protectyou.claims.claim.repository.ClaimEventRepository;
import com.protectyou.claims.claim.repository.ClaimRepository;
import com.protectyou.claims.common.exception.ApiException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The claim module's surface for other modules: lookups and the shared timeline. */
@Service
public class ClaimActivityServiceImpl implements ClaimActivityService {

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final AdjusterService adjusters;
    private final ClaimAccess access;
    private final Clock clock;

    ClaimActivityServiceImpl(ClaimRepository claims, ClaimEventRepository events, AdjusterService adjusters, ClaimAccess access,
            Clock clock) {
        this.claims = claims;
        this.events = events;
        this.adjusters = adjusters;
        this.access = access;
        this.clock = clock;
    }

    @Override
    public void requireAccess(Long claimId, Long adjusterId) {
        access.require(claimId, adjusterId);
    }

    @Override
    public boolean canAccess(Long claimId, Long adjusterId) {
        return access.allows(claimId, adjusterId);
    }

    @Override
    public ClaimContext context(Long claimId, Long adjusterId) {
        Claim claim = access.require(claimId, adjusterId);
        return new ClaimContext(claim.getStatus() == ClaimStatus.CLOSED, claim.getPolicy().getMarket());
    }

    /** Adds a timeline entry in the caller's transaction. {@code actorId} is null for system events. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void log(Long claimId, String type, String detail, Long actorId) {
        Adjuster actor = actorId == null ? null : adjusters.require(actorId);
        events.save(new ClaimEvent(claimId, type, detail, actor, clock.instant()));
    }

    /** Timeline entry that also marks the claim as recently worked. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void logActivity(Long claimId, String type, String detail, Long actorId) {
        log(claimId, type, detail, actorId);
        if (claims.touchUnlessClosed(claimId, clock.instant()) == 0) {
            throw ApiException.rule("The claim is closed. Reopen it first.");
        }
    }
}
