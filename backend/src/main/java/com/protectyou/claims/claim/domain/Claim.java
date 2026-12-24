package com.protectyou.claims.claim.domain;

import com.protectyou.claims.adjuster.domain.Adjuster;
import com.protectyou.claims.common.exception.ApiException;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.Formula;

/** Aggregate that owns the lifecycle and money rules. */
@Entity
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String claimNumber;
    @ManyToOne(fetch = FetchType.LAZY)
    private Policy policy;
    @ManyToOne(fetch = FetchType.LAZY)
    private Adjuster assignee;
    @Enumerated(EnumType.STRING)
    private ClaimStatus status;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    private LocalDate lossDate;
    private Instant reportedAt;
    private String description;
    private String currency;
    private BigDecimal reserveAmount;
    private BigDecimal paidAmount;
    private Instant updatedAt;
    @Version
    private long version;

    // Read-only columns used only for sorting.
    @Formula("reserve_amount - paid_amount")
    private BigDecimal outstandingSort;
    @Formula("case priority when 'HIGH' then 3 when 'MEDIUM' then 2 else 1 end")
    private int priorityRank;

    protected Claim() {
    }

    Claim(ClaimStatus status, BigDecimal reserve, BigDecimal paid) {
        this.status = status;
        this.reserveAmount = reserve;
        this.paidAmount = paid;
    }

    public void transitionTo(ClaimStatus target, String reason, Instant now) {
        if (!status.allowedNext().contains(target)) {
            throw ApiException.rule("Cannot move a claim from " + status + " to " + target + ".");
        }
        boolean reasonRequired = target == ClaimStatus.REJECTED || target == ClaimStatus.AWAITING_INFO
                || (target == ClaimStatus.UNDER_REVIEW
                        && status != ClaimStatus.NEW && status != ClaimStatus.AWAITING_INFO);
        if (reasonRequired && (reason == null || reason.isBlank())) {
            throw ApiException.rule("A reason is required to move to " + target + ".");
        }
        if ((target == ClaimStatus.CLOSED || target == ClaimStatus.REJECTED) && outstanding().signum() != 0) {
            throw ApiException.rule("Set the reserve to the paid amount before moving to " + target + ".");
        }
        status = target;
        updatedAt = now;
    }

    public void changeReserve(BigDecimal amount, Instant now) {
        if (status == ClaimStatus.CLOSED || status == ClaimStatus.REJECTED) {
            throw ApiException.rule("The reserve cannot change on a " + status + " claim.");
        }
        if (amount.compareTo(paidAmount) < 0) {
            throw ApiException.rule("The reserve cannot be below the amount already paid.");
        }
        reserveAmount = amount;
        updatedAt = now;
    }

    public void pay(BigDecimal amount, Instant now) {
        if (status != ClaimStatus.APPROVED) {
            throw ApiException.rule("Payments are only allowed on APPROVED claims.");
        }
        if (amount.signum() <= 0 || amount.compareTo(outstanding()) > 0) {
            throw ApiException.rule("Payment must be positive and no more than the outstanding amount.");
        }
        paidAmount = paidAmount.add(amount);
        updatedAt = now;
    }

    public BigDecimal outstanding() {
        return reserveAmount.subtract(paidAmount);
    }

    public Long getId() {
        return id;
    }

    public String getClaimNumber() {
        return claimNumber;
    }

    public Policy getPolicy() {
        return policy;
    }

    public Adjuster getAssignee() {
        return assignee;
    }

    public ClaimStatus getStatus() {
        return status;
    }

    public Priority getPriority() {
        return priority;
    }

    public LocalDate getLossDate() {
        return lossDate;
    }

    public Instant getReportedAt() {
        return reportedAt;
    }

    public String getDescription() {
        return description;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getReserveAmount() {
        return reserveAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
