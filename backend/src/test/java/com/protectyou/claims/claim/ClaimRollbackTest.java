package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.claim.repository.ClaimRepository;
import com.protectyou.claims.support.ApiTestSupport;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Fails each operation after all its rows have been written, just before commit, and checks that
 * none of them survive.
 */
class ClaimRollbackTest extends ApiTestSupport {

    @MockitoSpyBean
    private ClaimRepository claims;
    @Autowired
    private EntityManager entityManager;

    /** What the transaction could see at the moment it failed. */
    private final List<Map<String, Object>> written = new ArrayList<>();

    @Test
    void statusChangeAndTimelineEntryRollBackTogether() throws Exception {
        long id = newClaim("NEW", "0");
        failAfterWriting(id);

        mvc.perform(post("/api/v1/claims/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"toStatus":"UNDER_REVIEW","expectedVersion":0}"""))
                .andExpect(status().isInternalServerError());

        assertThat(written).singleElement().satisfies(row -> assertThat(row.toString())
                .contains("STATUS=UNDER_REVIEW", "VERSION=1", "EVENTS=1"));
        assertThat(state(id).toString()).contains("STATUS=NEW", "VERSION=0", "EVENTS=0");
    }

    @Test
    void failedPaymentLeavesNoFinancialStateAndCanBeRetried() throws Exception {
        long id = newClaim("APPROVED", "100");
        String body = """
                {"amount":60,"reference":"Invoice","requestId":"rollback-%d","expectedVersion":0}""".formatted(id);
        failAfterWriting(id);

        pay(id, body).andExpect(status().isInternalServerError());

        assertThat(written).singleElement().satisfies(row -> assertThat(row.toString())
                .contains("PAID_AMOUNT=60.00", "PAYMENTS=1", "EVENTS=1"));
        assertThat(state(id).toString()).contains("PAID_AMOUNT=0.00", "PAYMENTS=0", "EVENTS=0", "VERSION=0");

        // The same request succeeds once the fault is gone: its requestId was not used up.
        reset(claims);
        pay(id, body).andExpect(status().isOk());
        assertThat(state(id).toString()).contains("PAID_AMOUNT=60.00", "PAYMENTS=1");
    }

    private void failAfterWriting(long claimId) {
        doAnswer(invocation -> {
            entityManager.flush();   // send the pending changes, as the real flush would
            written.add(state(claimId));
            throw new IllegalStateException("Injected failure before commit");
        }).when(claims).flush();
    }

    private Map<String, Object> state(long id) {
        return jdbc.queryForMap("""
                SELECT status, version, paid_amount,
                    (SELECT COUNT(*) FROM payment WHERE claim_id = claim.id) AS payments,
                    (SELECT COUNT(*) FROM claim_event WHERE claim_id = claim.id) AS events
                FROM claim WHERE id = ?""", id);
    }

    private ResultActions pay(long id, String body) throws Exception {
        return mvc.perform(post("/api/v1/claims/{id}/payments", id)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
