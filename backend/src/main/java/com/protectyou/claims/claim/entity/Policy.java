package com.protectyou.claims.claim.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.LocalDate;

@Entity
public class Policy {

    @Id
    private Long id;
    private String policyNumber;
    @Enumerated(EnumType.STRING)
    private PolicyType type;
    private String market;
    @ManyToOne(fetch = FetchType.LAZY)
    private Claimant holder;
    private LocalDate startDate;
    private LocalDate endDate;

    public String getPolicyNumber() {
        return policyNumber;
    }

    public PolicyType getType() {
        return type;
    }

    public String getMarket() {
        return market;
    }

    public Claimant getHolder() {
        return holder;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
