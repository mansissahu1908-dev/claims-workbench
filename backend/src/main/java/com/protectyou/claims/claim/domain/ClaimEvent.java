package com.protectyou.claims.claim.domain;

import com.protectyou.claims.adjuster.domain.Adjuster;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;

@Entity
public class ClaimEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    private String type;
    private String detail;
    @ManyToOne(fetch = FetchType.LAZY)
    private Adjuster actor;
    private Instant occurredAt;

    protected ClaimEvent() {
    }

    public ClaimEvent(Long claimId, String type, String detail, Adjuster actor, Instant occurredAt) {
        this.claimId = claimId;
        this.type = type;
        this.detail = detail;
        this.actor = actor;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getDetail() {
        return detail;
    }

    public Adjuster getActor() {
        return actor;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
