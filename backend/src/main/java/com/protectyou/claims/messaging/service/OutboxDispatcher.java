package com.protectyou.claims.messaging.service;

import com.protectyou.claims.claim.service.ClaimActivityService;
import com.protectyou.claims.messaging.entity.RepairerMessage;
import com.protectyou.claims.messaging.gateway.PartnerUnavailableException;
import com.protectyou.claims.messaging.gateway.RepairerGateway;
import com.protectyou.claims.messaging.repository.RepairerMessageRepository;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Delivers PENDING messages. Assumes one application instance. */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final RepairerMessageRepository messages;
    private final RepairerGateway gateway;
    private final ClaimActivityService activity;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration retryDelay;

    OutboxDispatcher(RepairerMessageRepository messages, RepairerGateway gateway, ClaimActivityService activity,
            TransactionTemplate transaction, Clock clock,
            @Value("${app.outbox.max-attempts}") int maxAttempts,
            @Value("${app.outbox.retry-delay-ms}") long retryDelayMs) {
        this.messages = messages;
        this.gateway = gateway;
        this.activity = activity;
        this.transaction = transaction;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.retryDelay = Duration.ofMillis(retryDelayMs);
    }

    @Scheduled(fixedDelayString = "${app.outbox.delay-ms}", initialDelayString = "${app.outbox.delay-ms}")
    public void dispatch() {
        messages.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
                RepairerMessage.Status.PENDING, clock.instant()).forEach(this::deliverSafely);
    }

    private void deliverSafely(RepairerMessage message) {
        try {
            deliver(message);
        } catch (RuntimeException e) {
            // Still PENDING in the database, so the next run picks it up again.
            log.error("Could not record the delivery of message {}", message.getId(), e);
        }
    }

    private void deliver(RepairerMessage message) {
        // The partner call stays outside the transaction so a slow partner holds no database locks.
        try {
            gateway.send(message.getId(), message.getRepairer().getEmail(), message.getBody());
            message.delivered(clock.instant());
        } catch (PartnerUnavailableException e) {
            log.info("Message {} deferred: {}", message.getId(), e.getMessage());
            message.defer(clock.instant().plus(e.retryAfter()));
        } catch (RuntimeException e) {
            log.warn("Delivery of message {} failed: {}", message.getId(), e.getMessage());
            message.deliveryFailed(clock.instant(), maxAttempts, retryDelay);
        }
        transaction.executeWithoutResult(tx -> {
            messages.save(message);
            if (message.getStatus() != RepairerMessage.Status.PENDING) {
                activity.log(message.getClaimId(), "MESSAGE_" + message.getStatus(),
                        "To " + message.getRepairer().getName(), null);
            }
        });
    }
}
