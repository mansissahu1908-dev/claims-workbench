package com.protectyou.claims.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.messaging.service.OutboxDispatcher;
import com.protectyou.claims.support.ApiTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class MessageApiTest extends ApiTestSupport {

    @Autowired
    private OutboxDispatcher dispatcher;

    private long local;   // a reachable repairer in the claim's market

    @BeforeEach
    void createRepairer() {
        local = data.repairer("SG", "partner.example");
    }

    @Test
    void messageIsAcceptedThenDelivered() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");

        queue(id, local, "ok-" + id);
        queue(id, local, "ok-" + id);
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).hasSize(1);

        dispatcher.dispatch();

        assertThat(fetch("/api/v1/claims/" + id + "/messages").get(0).get("status").asText()).isEqualTo("SENT");
    }

    @Test
    void unreachableRepairerEndsInFailedAndCanBeRetried() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");
        queue(id, data.repairer("SG", "unreliable.example"), "fail-" + id);

        for (int attempt = 0; attempt < 3; attempt++) {
            dispatcher.dispatch();
        }
        var message = fetch("/api/v1/claims/" + id + "/messages").get(0);
        assertThat(message.get("status").asText()).isEqualTo("FAILED");
        assertThat(message.get("attempts").asInt()).isEqualTo(3);

        mvc.perform(post("/api/v1/messages/{m}/retry", message.get("id").asLong()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void deliveredMessageIsNeverSentAgain() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");
        queue(id, local, "once-" + id);
        dispatcher.dispatch();
        long messageId = fetch("/api/v1/claims/" + id + "/messages").get(0).get("id").asLong();

        // Another dispatch run, a manual retry and a repeated request must all leave it alone.
        dispatcher.dispatch();
        mvc.perform(post("/api/v1/messages/{m}/retry", messageId))
                .andExpect(status().isUnprocessableEntity());
        queue(id, local, "once-" + id);
        dispatcher.dispatch();

        var messages = fetch("/api/v1/claims/" + id + "/messages");
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).get("status").asText()).isEqualTo("SENT");
        assertThat(messages.get(0).get("attempts").asInt()).isEqualTo(1);   // one delivery, ever
    }

    @Test
    void repairerFromAnotherMarketIsRefused() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");   // a Singapore claim

        send(id, data.repairer("HK", "partner.example"), "Please quote", "market-" + id)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).isEmpty();
    }

    @Test
    void closedClaimRefusesNewMessages() throws Exception {
        long id = newClaim("CLOSED", "0");

        send(id, local, "Please quote", "closed-" + id)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).isEmpty();
    }

    @Test
    void reusedRequestIdWithAnotherMessageIsRefused() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");
        queue(id, local, "reuse-" + id);

        send(id, local, "A different request", "reuse-" + id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_REQUEST"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).hasSize(1);
    }

    private void queue(long claimId, long repairerId, String requestId) throws Exception {
        send(claimId, repairerId, "Please quote", requestId).andExpect(status().isAccepted());
    }

    private ResultActions send(long claimId, long repairerId, String body, String requestId) throws Exception {
        return mvc.perform(post("/api/v1/claims/{id}/messages", claimId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"repairerId":%d,"body":"%s","requestId":"%s"}""".formatted(repairerId, body, requestId)));
    }
}
