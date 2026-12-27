package com.protectyou.claims.claim.mapper;

import com.protectyou.claims.adjuster.dto.AdjusterResponse;
import com.protectyou.claims.claim.entity.Claim;
import com.protectyou.claims.claim.entity.Claimant;
import com.protectyou.claims.claim.entity.ClaimEvent;
import com.protectyou.claims.claim.entity.Policy;
import com.protectyou.claims.claim.dto.ClaimantResponse;
import com.protectyou.claims.claim.dto.ClaimDetailResponse;
import com.protectyou.claims.claim.dto.ClaimSummaryResponse;
import com.protectyou.claims.claim.dto.EventResponse;
import com.protectyou.claims.claim.dto.PolicyResponse;
import org.springframework.stereotype.Component;

/** Turns entities into API responses. Call inside a transaction: relations load lazily. */
@Component
public class ClaimMapper {

    public ClaimSummaryResponse summary(Claim c, boolean stale) {
        Policy p = c.getPolicy();
        return new ClaimSummaryResponse(c.getId(), c.getClaimNumber(), p.getHolder().getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), stale);
    }

    public ClaimDetailResponse detail(Claim c, boolean stale) {
        Policy p = c.getPolicy();
        Claimant holder = p.getHolder();
        return new ClaimDetailResponse(c.getId(), c.getClaimNumber(), holder.getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), stale, c.getVersion(), c.getLossDate(), c.getDescription(),
                c.getReserveAmount(), c.getPaidAmount(),
                new AdjusterResponse(c.getAssignee().getId(), c.getAssignee().getName()),
                new ClaimantResponse(holder.getName(), holder.getEmail(), holder.getPhone()),
                new PolicyResponse(p.getPolicyNumber(), p.getType(), p.getStartDate(), p.getEndDate()),
                c.getStatus().allowedNext());
    }

    public EventResponse event(ClaimEvent e) {
        return new EventResponse(e.getId(), e.getType(), e.getDetail(),
                e.getActor() == null ? "System" : e.getActor().getName(), e.getOccurredAt());
    }
}
