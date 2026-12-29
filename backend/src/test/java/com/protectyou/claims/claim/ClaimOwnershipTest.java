package com.protectyou.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.support.ApiTestSupport;
import com.protectyou.claims.support.TestData.TestAdjuster;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Only a claim's assignee may see or change it. "Theirs" belongs to another adjuster. */
class ClaimOwnershipTest extends ApiTestSupport {

    private static final long MISSING = 999_999_999L;

    private TestAdjuster other;
    private long mine;
    private long theirs;
    private long repairer;

    @BeforeEach
    void claimsForTwoAdjusters() {
        other = data.adjuster();
        mine = newClaim("APPROVED", "100");
        theirs = data.claim(data.policy("SG", "Claimant " + UUID.randomUUID()), other.id(), "APPROVED", "SGD", "100");
        repairer = data.repairer("SG", "partner.example");
    }

    @Test
    void eachAdjusterCanReadTheirOwnClaim() throws Exception {
        mvc.perform(get("/api/v1/claims/{id}", mine)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/claims/{id}", theirs).with(as(other))).andExpect(status().isOk());
    }

    @Test
    void anotherAdjustersClaimCannotBeRead() throws Exception {
        for (String path : new String[] {"", "/events", "/documents", "/messages"}) {
            assertHidden(get("/api/v1/claims/" + theirs + path), "Claim " + theirs);
            assertHidden(get("/api/v1/claims/" + MISSING + path), "Claim " + MISSING);
        }
    }

    @Test
    void anotherAdjustersClaimCannotBeChanged() throws Exception {
        Map<String, Object> before = state(theirs);

        for (var request : writes(theirs)) {
            assertHidden(request, "Claim " + theirs);
        }
        // A claimed identity in a header changes nothing.
        assertHidden(get("/api/v1/claims/" + theirs).header("X-Adjuster-Id", other.id()), "Claim " + theirs);
        // A wrong version must not answer 409, which would confirm that the claim exists.
        assertHidden(json(put("/api/v1/claims/{id}/reserve", theirs),
                "{\"amount\":500,\"reason\":\"x\",\"expectedVersion\":99}"), "Claim " + theirs);

        assertThat(state(theirs)).isEqualTo(before);
    }

    @Test
    void repeatingTheOwnersRequestIdRevealsNothing() throws Exception {
        String requestId = "owner-" + theirs;
        String payment = "{\"amount\":10,\"reference\":\"Invoice\",\"requestId\":\"" + requestId
                + "\",\"expectedVersion\":0}";
        String message = "{\"repairerId\":" + repairer + ",\"body\":\"Please quote\",\"requestId\":\""
                + requestId + "\"}";
        mvc.perform(json(post("/api/v1/claims/{id}/payments", theirs), payment).with(as(other)))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/v1/claims/{id}/messages", theirs), message).with(as(other)))
                .andExpect(status().isAccepted());
        mvc.perform(multipart("/api/v1/claims/{id}/documents", theirs).file(pdf()).param("requestId", requestId)
                .with(as(other))).andExpect(status().isCreated());

        // Aimed at their claim: the same "not found" as anything else.
        assertHidden(json(post("/api/v1/claims/{id}/payments", theirs), payment), "Claim " + theirs);
        assertHidden(json(post("/api/v1/claims/{id}/messages", theirs), message), "Claim " + theirs);
        assertHidden(multipart("/api/v1/claims/{id}/documents", theirs).file(pdf()).param("requestId", requestId),
                "Claim " + theirs);
        // Aimed at my own claim: refused as a reused id, without returning their record.
        for (var request : List.of(json(post("/api/v1/claims/{id}/payments", mine), payment),
                json(post("/api/v1/claims/{id}/messages", mine), message),
                multipart("/api/v1/claims/{id}/documents", mine).file(pdf()).param("requestId", requestId))) {
            mvc.perform(request)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_REQUEST"))
                    .andExpect(jsonPath("$.id").doesNotExist());
        }
    }

    @Test
    void anotherAdjustersDocumentCannotBeDownloadedByItsId() throws Exception {
        String body = mvc.perform(multipart("/api/v1/claims/{id}/documents", theirs).file(pdf()).with(as(other)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long document = json.readTree(body).get("id").asLong();

        assertHidden(get("/api/v1/documents/{id}/content", document), "Document " + document);
        assertHidden(get("/api/v1/documents/{id}/content", MISSING), "Document " + MISSING);
        mvc.perform(get("/api/v1/documents/{id}/content", document).with(as(other))).andExpect(status().isOk());
    }

    @Test
    void anotherAdjustersMessageCannotBeRetriedByItsId() throws Exception {
        mvc.perform(json(post("/api/v1/claims/{id}/messages", theirs), "{\"repairerId\":" + repairer
                        + ",\"body\":\"Please quote\",\"requestId\":\"retry-" + theirs + "\"}").with(as(other)))
                .andExpect(status().isAccepted());
        long message = jdbc.queryForObject("SELECT id FROM repairer_message WHERE claim_id = ?", Long.class, theirs);

        // Still PENDING: must not answer "only FAILED messages can be retried".
        assertHidden(post("/api/v1/messages/{id}/retry", message), "Message " + message);
        jdbc.update("UPDATE repairer_message SET status = 'FAILED' WHERE id = ?", message);
        assertHidden(post("/api/v1/messages/{id}/retry", message), "Message " + message);
        assertHidden(post("/api/v1/messages/{id}/retry", MISSING), "Message " + MISSING);

        assertThat(jdbc.queryForObject("SELECT status FROM repairer_message WHERE id = ?", String.class, message))
                .isEqualTo("FAILED");
    }

    @Test
    void caseloadShowsOnlyTheSignedInAdjustersClaims() throws Exception {
        TestAdjuster owner = data.adjuster();
        String marker = UUID.randomUUID().toString();
        long policy = data.policy("SG", "Claimant " + marker);
        data.claim(policy, owner.id(), "APPROVED", "SGD", "100");
        data.claim(policy, owner.id(), "APPROVED", "SGD", "20");
        data.claim(policy, other.id(), "APPROVED", "SGD", "5000");   // same claimant, someone else's claim

        for (int page = 0; page < 2; page++) {
            mvc.perform(get("/api/v1/claims").with(as(owner)).param("q", marker).param("status", "APPROVED")
                            .param("market", "SG").param("type", "MOTOR").param("size", "1")
                            .param("page", "" + page).param("assigneeId", "" + other.id())
                            .param("sort", "outstanding,desc"))   // newest-first would tie on equal timestamps
                    .andExpect(jsonPath("$.totalItems").value(2))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].outstanding").value(page == 0 ? 100.0 : 20.0));
        }
        mvc.perform(get("/api/v1/claims/summary").with(as(owner)).param("assigneeId", "" + other.id()))
                .andExpect(jsonPath("$.openCount").value(2))
                .andExpect(jsonPath("$.exposure[0].outstanding").value(120.0));
    }

    @Test
    void nothingIsAvailableWithoutSigningIn() throws Exception {
        for (var request : List.of(get("/api/v1/claims"), get("/api/v1/claims/summary"),
                get("/api/v1/claims/{id}", mine), get("/api/v1/claims/{id}/events", mine),
                get("/api/v1/claims/{id}/documents", mine), get("/api/v1/claims/{id}/messages", mine),
                get("/api/v1/documents/{id}/content", MISSING))) {
            mvc.perform(request.with(anonymous())).andExpect(status().isUnauthorized());
        }
        for (var request : writes(mine)) {
            mvc.perform(request.with(anonymous())).andExpect(status().isUnauthorized());
        }
    }

    /** Each is valid for an APPROVED claim at version 0, so only ownership or sign-in can refuse it. */
    private List<MockHttpServletRequestBuilder> writes(long claim) {
        return List.of(
                json(post("/api/v1/claims/{id}/status", claim),
                        "{\"toStatus\":\"UNDER_REVIEW\",\"reason\":\"x\",\"expectedVersion\":0}"),
                json(put("/api/v1/claims/{id}/reserve", claim),
                        "{\"amount\":500,\"reason\":\"x\",\"expectedVersion\":0}"),
                json(post("/api/v1/claims/{id}/payments", claim), "{\"amount\":10,\"reference\":\"x\",\"requestId\":\""
                        + UUID.randomUUID() + "\",\"expectedVersion\":0}"),
                multipart("/api/v1/claims/{id}/documents", claim).file(pdf()),
                json(post("/api/v1/claims/{id}/messages", claim), "{\"repairerId\":" + repairer
                        + ",\"body\":\"Please quote\",\"requestId\":\"" + UUID.randomUUID() + "\"}"),
                post("/api/v1/messages/{id}/retry", MISSING));
    }

    private void assertHidden(MockHttpServletRequestBuilder request, String subject) throws Exception {
        // writes() includes a retry of a message that does not exist, whatever the claim.
        var response = mvc.perform(request).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
        String detail = json.readTree(response).get("detail").asText();
        assertThat(detail).isIn(subject + " not found", "Message " + MISSING + " not found");
    }

    private Map<String, Object> state(long claim) {
        return jdbc.queryForMap("""
                SELECT status, version, reserve_amount, paid_amount, updated_at,
                    (SELECT COUNT(*) FROM payment WHERE claim_id = claim.id) AS payments,
                    (SELECT COUNT(*) FROM claim_event WHERE claim_id = claim.id) AS events,
                    (SELECT COUNT(*) FROM claim_document WHERE claim_id = claim.id) AS documents,
                    (SELECT COUNT(*) FROM repairer_message WHERE claim_id = claim.id) AS messages
                FROM claim WHERE id = ?""", claim);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockMultipartFile pdf() {
        return new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4 a".getBytes());
    }
}
