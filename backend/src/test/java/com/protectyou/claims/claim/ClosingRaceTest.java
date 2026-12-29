package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.protectyou.claims.claim.service.ClaimActivityService;
import com.protectyou.claims.common.exception.ApiException;
import com.protectyou.claims.support.ApiTestSupport;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** A document or message must not land on a claim that is being closed at the same moment. */
class ClosingRaceTest extends ApiTestSupport {

    @Autowired
    private ClaimActivityService activity;
    @Autowired
    private TransactionTemplate transaction;

    @Test
    void activityWaitingOnACloseIsRefusedOnceItCommits() throws Exception {
        long id = newClaim("APPROVED", "0");
        CompletableFuture<Void>[] upload = new CompletableFuture[1];

        transaction.executeWithoutResult(closing -> {
            jdbc.update("UPDATE claim SET status = 'CLOSED' WHERE id = ?", id);
            // Starts while the close is uncommitted, so it still sees an open claim.
            upload[0] = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(tx -> {
                assertThat(activity.context(id, adjuster.id()).closed()).isFalse();
                activity.logActivity(id, "DOCUMENT_UPLOADED", "late.pdf", null);
            }));
            sleep();
        });

        assertThatThrownBy(() -> upload[0].get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(ApiException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM claim_event WHERE claim_id = ? "
                + "AND type = 'DOCUMENT_UPLOADED'", Integer.class, id)).isZero();
    }

    private static void sleep() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
