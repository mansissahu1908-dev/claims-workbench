package com.protectyou.claims.claim.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    private BigDecimal amount;
    private String reference;
    private String requestId;
    private Instant createdAt;

    protected Payment() {
    }

    public Payment(Long claimId, BigDecimal amount, String reference, String requestId, Instant createdAt) {
        this.claimId = claimId;
        this.amount = amount;
        this.reference = reference;
        this.requestId = requestId;
        this.createdAt = createdAt;
    }

    public Long getClaimId() {
        return claimId;
    }

    public String getReference() {
        return reference;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
