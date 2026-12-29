package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.protectyou.claims.claim.dto.PaymentRequest;
import com.protectyou.claims.claim.service.ClaimService;
import com.protectyou.claims.support.ApiTestSupport;
import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

/** Two payments that each fit the outstanding amount, but not together, overlap. */
class ConcurrentPaymentTest extends ApiTestSupport {

    @Autowired
    private ClaimService claims;
    @Autowired
    private TransactionTemplate transaction;

    @Test
    void overlappingPaymentsCannotOverpay() throws Exception {
        long id = newClaim("APPROVED", "100");
        CompletableFuture<?>[] second = new CompletableFuture<?>[1];

        transaction.executeWithoutResult(first -> {
            claims.pay(id, payment("first-" + id), adjuster.id());
            // Starts before the first commits, so it passes both the version and the amount checks.
            second[0] = CompletableFuture.runAsync(() -> claims.pay(id, payment("second-" + id), adjuster.id()));
            sleep();
            assertThat(second[0]).isNotDone();   // waiting for the row the first payment changed
        });

        assertThatThrownBy(() -> second[0].get(10, TimeUnit.SECONDS))
                .hasCauseInstanceOf(OptimisticLockingFailureException.class);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM claim WHERE id = ?", BigDecimal.class, id))
                .isEqualByComparingTo("60");
        assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE claim_id = ?", BigDecimal.class, id))
                .isEqualByComparingTo("60");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM claim_event WHERE claim_id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    private static PaymentRequest payment(String requestId) {
        return new PaymentRequest(new BigDecimal("60"), "Repair invoice", requestId, 0L);
    }

    private static void sleep() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
