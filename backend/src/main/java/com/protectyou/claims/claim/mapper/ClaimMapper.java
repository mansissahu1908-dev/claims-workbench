package com.protectyou.claims.claim.mapper;

import com.protectyou.claims.adjuster.dto.AdjusterView;
import com.protectyou.claims.claim.domain.Claim;
import com.protectyou.claims.claim.domain.Claimant;
import com.protectyou.claims.claim.domain.ClaimEvent;
import com.protectyou.claims.claim.domain.Policy;
import com.protectyou.claims.claim.dto.ClaimantView;
import com.protectyou.claims.claim.dto.ClaimDetail;
import com.protectyou.claims.claim.dto.ClaimSummary;
import com.protectyou.claims.claim.dto.EventView;
import com.protectyou.claims.claim.dto.PolicyView;
import org.springframework.stereotype.Component;

/** Turns entities into API responses. Call inside a transaction: relations load lazily. */
@Component
public class ClaimMapper {

    public ClaimSummary summary(Claim c, boolean stale) {
        Policy p = c.getPolicy();
        return new ClaimSummary(c.getId(), c.getClaimNumber(), p.getHolder().getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), stale);
    }

    public ClaimDetail detail(Claim c, boolean stale) {
        Policy p = c.getPolicy();
        Claimant holder = p.getHolder();
        return new ClaimDetail(c.getId(), c.getClaimNumber(), holder.getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), stale, c.getVersion(), c.getLossDate(), c.getDescription(),
                c.getReserveAmount(), c.getPaidAmount(),
                new AdjusterView(c.getAssignee().getId(), c.getAssignee().getName()),
                new ClaimantView(holder.getName(), holder.getEmail(), holder.getPhone()),
                new PolicyView(p.getPolicyNumber(), p.getType(), p.getStartDate(), p.getEndDate()),
                c.getStatus().allowedNext());
    }

    public EventView event(ClaimEvent e) {
        return new EventView(e.getId(), e.getType(), e.getDetail(),
                e.getActor() == null ? "System" : e.getActor().getName(), e.getOccurredAt());
    }
}
