package com.protectyou.claims.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.messaging.service.OutboxDispatcher;
import com.protectyou.claims.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class MessageApiTest extends ApiTestSupport {

    @Autowired
    private OutboxDispatcher dispatcher;

    @Test
    void messageIsAcceptedThenDelivered() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");

        queue(id, 1, "ok-" + id);
        queue(id, 1, "ok-" + id);
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).hasSize(1);

        dispatcher.dispatch();

        assertThat(fetch("/api/v1/claims/" + id + "/messages").get(0).get("status").asText()).isEqualTo("SENT");
    }

    @Test
    void unreachableRepairerEndsInFailedAndCanBeRetried() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");
        queue(id, 2, "fail-" + id);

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
        queue(id, 1, "once-" + id);
        dispatcher.dispatch();
        long messageId = fetch("/api/v1/claims/" + id + "/messages").get(0).get("id").asLong();

        // Another dispatch run, a manual retry and a repeated request must all leave it alone.
        dispatcher.dispatch();
        mvc.perform(post("/api/v1/messages/{m}/retry", messageId))
                .andExpect(status().isUnprocessableEntity());
        queue(id, 1, "once-" + id);
        dispatcher.dispatch();

        var messages = fetch("/api/v1/claims/" + id + "/messages");
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).get("status").asText()).isEqualTo("SENT");
        assertThat(messages.get(0).get("attempts").asInt()).isEqualTo(1);   // one delivery, ever
    }

    @Test
    void repairerFromAnotherMarketIsRefused() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");   // a Singapore claim

        send(id, 3, "Please quote", "market-" + id)   // repairer 3 is in Hong Kong
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).isEmpty();
    }

    @Test
    void closedClaimRefusesNewMessages() throws Exception {
        long id = newClaim("CLOSED", "0");

        send(id, 1, "Please quote", "closed-" + id)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).isEmpty();
    }

    @Test
    void reusedRequestIdWithAnotherMessageIsRefused() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");
        queue(id, 1, "reuse-" + id);

        send(id, 1, "A different request", "reuse-" + id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_REQUEST"));
        assertThat(fetch("/api/v1/claims/" + id + "/messages")).hasSize(1);
    }

    private void queue(long claimId, int repairerId, String requestId) throws Exception {
        send(claimId, repairerId, "Please quote", requestId).andExpect(status().isAccepted());
    }

    private ResultActions send(long claimId, int repairerId, String body, String requestId) throws Exception {
        return mvc.perform(post("/api/v1/claims/{id}/messages", claimId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"repairerId":%d,"body":"%s","requestId":"%s"}""".formatted(repairerId, body, requestId)));
    }
}
