package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.support.ApiTestSupport;
import java.util.UUID;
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
                .andExpect(jsonPath("$[0].actor").value(adjuster.name()));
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
        // An adjuster and claimant of their own, so other tests' claims cannot change the figures.
        var owner = data.adjuster();
        String marker = UUID.randomUUID().toString();
        long policy = data.policy("TH", "Claimant " + marker);
        long large = data.claim(policy, owner.id(), "UNDER_REVIEW", "THB", "300000");
        long small = data.claim(policy, owner.id(), "UNDER_REVIEW", "THB", "10000");
        long none = data.claim(policy, owner.id(), "UNDER_REVIEW", "THB", "0");
        jdbc.update("UPDATE claim SET priority = 'HIGH', updated_at = DATEADD('DAY', -8, CURRENT_TIMESTAMP) "
                + "WHERE id = ?", large);
        jdbc.update("UPDATE claim SET priority = 'MEDIUM' WHERE id = ?", none);

        // Part of the name, in another case. The default order (newest first) would put "large" last.
        mvc.perform(get("/api/v1/claims").with(as(owner)).param("q", marker.substring(9, 23).toUpperCase())
                        .param("sort", "outstanding,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.items[0].claimNumber").value(claimNumber(large)))
                .andExpect(jsonPath("$.items[1].claimNumber").value(claimNumber(small)))
                .andExpect(jsonPath("$.items[2].claimNumber").value(claimNumber(none)));
        mvc.perform(get("/api/v1/claims").with(as(owner)).param("sort", "priority,desc"))
                .andExpect(jsonPath("$.items[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.items[1].priority").value("MEDIUM"))
                .andExpect(jsonPath("$.items[2].priority").value("LOW"));
        mvc.perform(get("/api/v1/claims/summary").with(as(owner)))
                .andExpect(jsonPath("$.exposure[?(@.currency=='THB')].outstanding").value(310000.0))
                .andExpect(jsonPath("$.staleCount").value(1));
        mvc.perform(get("/api/v1/claims").param("sort", "bogus"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidPagingIsRefused() throws Exception {
        for (String[] param : new String[][] {{"page", "-1"}, {"size", "0"}, {"size", "101"}, {"page", "abc"}}) {
            mvc.perform(get("/api/v1/claims").param(param[0], param[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION"));
        }
    }

    @Test
    void malformedIdIsRefused() throws Exception {
        for (String url : new String[] {"/api/v1/claims/abc", "/api/v1/claims/abc/events",
                "/api/v1/documents/abc/content"}) {
            mvc.perform(get(url))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION"));
        }
    }

    @Test
    void invalidPaymentAmountsAreRefusedAndNothingIsPaid() throws Exception {
        long id = newClaim("APPROVED", "100");

        // zero, negative, too many decimals, too large, not a number, missing
        for (String amount : new String[] {"0", "-5", "1.001", "100000000000000", "\"ten\"", "null"}) {
            send(post("/api/v1/claims/{id}/payments", id), """
                    {"amount":%s,"reference":"Invoice","requestId":"bad-%d","expectedVersion":0}"""
                    .formatted(amount, id))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION"));
        }

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment WHERE claim_id = ?", Integer.class, id))
                .isZero();
    }

    private String claimNumber(long id) {
        return jdbc.queryForObject("SELECT claim_number FROM claim WHERE id = ?", String.class, id);
    }
}
