package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

class ClaimApiTest extends ApiTestSupport {

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void statusChangeBumpsVersionAndWritesTimeline() throws Exception {
        long id = newClaim("NEW", "0");

        send(post("/api/v1/claims/{id}/status", id), """
                {"toStatus":"UNDER_REVIEW","expectedVersion":0}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

        mvc.perform(get("/api/v1/claims/{id}/events", id))
                .andExpect(jsonPath("$[0].type").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$[0].actor").value("Asha Tan"));
    }

    @Test
    void staleVersionIsRejected() throws Exception {
        long id = newClaim("UNDER_REVIEW", "100");
        String body = """
                {"amount":200,"reason":"Estimate","expectedVersion":0}""";

        send(put("/api/v1/claims/{id}/reserve", id), body).andExpect(status().isOk());
        send(put("/api/v1/claims/{id}/reserve", id), body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_CLAIM"));
    }

    @Test
    void illegalTransitionIs422AndChangesNothing() throws Exception {
        long id = newClaim("NEW", "0");

        send(post("/api/v1/claims/{id}/status", id), """
                {"toStatus":"APPROVED","expectedVersion":0}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));

        assertThat(fetch("/api/v1/claims/" + id).get("status").asText()).isEqualTo("NEW");
    }

    @Test
    void retriedPaymentIsAppliedOnce() throws Exception {
        long id = newClaim("APPROVED", "500");
        String body = """
                {"amount":100,"reference":"INV-1","requestId":"retry-%d","expectedVersion":0}""".formatted(id);

        send(post("/api/v1/claims/{id}/payments", id), body).andExpect(status().isOk());
        send(post("/api/v1/claims/{id}/payments", id), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(100.0))
                .andExpect(jsonPath("$.outstanding").value(400.0));
    }

    @Test
    void reusedRequestIdWithAnotherReferenceIsRefused() throws Exception {
        long id = newClaim("APPROVED", "500");
        String body = """
                {"amount":100,"reference":"%s","requestId":"ref-%d","expectedVersion":0}""";

        send(post("/api/v1/claims/{id}/payments", id), body.formatted("INV-1", id)).andExpect(status().isOk());
        send(post("/api/v1/claims/{id}/payments", id), body.formatted("INV-2", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_REQUEST"));
    }

    @Test
    void frameworkErrorsAlsoCarryACode() throws Exception {
        mvc.perform(get("/api/v1/claims/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"));
        mvc.perform(get("/api/v1/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void invalidInputAndAnonymousRequestsAreExplained() throws Exception {
        long id = newClaim("UNDER_REVIEW", "0");

        send(put("/api/v1/claims/{id}/reserve", id), """
                {"amount":-1,"reason":"","expectedVersion":0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.reason").exists());

        mvc.perform(post("/api/v1/claims/{id}/status", id).with(anonymous()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"toStatus":"APPROVED","expectedVersion":0}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void caseloadSupportsSearchSortAndSummary() throws Exception {
        mvc.perform(get("/api/v1/claims").param("q", "emily").param("sort", "outstanding,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].claimNumber").value("CLM-0002"));
        mvc.perform(get("/api/v1/claims").param("sort", "priority,desc"))
                .andExpect(jsonPath("$.items[0].priority").value("HIGH"));
        mvc.perform(get("/api/v1/claims/summary").param("assigneeId", "2"))
                .andExpect(jsonPath("$.exposure[?(@.currency=='THB')].outstanding").value(310000.0))
                .andExpect(jsonPath("$.staleCount").value(1));
        mvc.perform(get("/api/v1/claims").param("sort", "bogus"))
                .andExpect(status().isBadRequest());
    }
}
