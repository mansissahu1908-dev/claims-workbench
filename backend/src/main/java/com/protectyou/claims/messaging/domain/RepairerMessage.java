package com.protectyou.claims.messaging.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Duration;
import java.time.Instant;

/** A message and, while PENDING, its own outbox entry. */
@Entity
public class RepairerMessage {

    public enum Status {
        PENDING, SENT, FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    @ManyToOne(fetch = FetchType.EAGER)
    private Repairer repairer;
    private String body;
    @Enumerated(EnumType.STRING)
    private Status status;
    private int attempts;
    private Instant nextAttemptAt;
    private String requestId;
    private Long createdBy;
    private Instant createdAt;
    private Instant sentAt;

    protected RepairerMessage() {
    }

    public RepairerMessage(Long claimId, Repairer repairer, String body, String requestId, Long createdBy, Instant now) {
        this.claimId = claimId;
        this.repairer = repairer;
        this.body = body;
        this.requestId = requestId;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.nextAttemptAt = now;
        this.status = Status.PENDING;
    }

    public void delivered(Instant now) {
        attempts++;
        status = Status.SENT;
        sentAt = now;
    }

    public void deliveryFailed(Instant now, int maxAttempts, Duration retryDelay) {
        attempts++;
        if (attempts >= maxAttempts) {
            status = Status.FAILED;
        } else {
            nextAttemptAt = now.plus(retryDelay.multipliedBy(attempts));
        }
    }

    /** Waits without using up an attempt: the partner was never called. */
    public void defer(Instant until) {
        nextAttemptAt = until;
    }

    public void requeue(Instant now) {
        status = Status.PENDING;
        attempts = 0;
        nextAttemptAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getClaimId() {
        return claimId;
    }

    public Repairer getRepairer() {
        return repairer;
    }

    public String getBody() {
        return body;
    }

    public Status getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
