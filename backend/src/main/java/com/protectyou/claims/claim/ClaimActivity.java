package com.protectyou.claims.claim;

import com.protectyou.claims.common.ApiException;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The claim module's surface for other modules: lookups and the shared timeline. */
@Component
public class ClaimActivity {

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final AdjusterRepository adjusters;
    private final Clock clock;

    ClaimActivity(ClaimRepository claims, ClaimEventRepository events, AdjusterRepository adjusters, Clock clock) {
        this.claims = claims;
        this.events = events;
        this.adjusters = adjusters;
        this.clock = clock;
    }

    public Claim claim(Long id) {
        return claims.findById(id).orElseThrow(() -> ApiException.notFound("Claim", id));
    }

    public Adjuster adjuster(Long id) {
        return adjusters.findById(id).orElseThrow(ApiException::unknownAdjuster);
    }

    /** Adds a timeline entry in the caller's transaction. {@code actor} is null for system events. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void log(Long claimId, String type, String detail, Adjuster actor) {
        events.save(new ClaimEvent(claimId, type, detail, actor, clock.instant()));
    }

    /** Timeline entry that also marks the claim as recently worked. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void logActivity(Long claimId, String type, String detail, Adjuster actor) {
        log(claimId, type, detail, actor);
        claims.touch(claimId, clock.instant());
    }
}
