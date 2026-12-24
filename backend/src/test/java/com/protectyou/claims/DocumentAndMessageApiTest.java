package com.protectyou.claims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.messaging.service.OutboxDispatcher;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class DocumentAndMessageApiTest extends ApiTestSupport {

    @Autowired
    private OutboxDispatcher dispatcher;

    @Test
    void uploadedDocumentCanBeDownloaded() throws Exception {
        long id = newClaim("NEW", "0");
        byte[] pdf = "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII);
        var file = new MockMultipartFile("file", "../../report.pdf", "application/pdf", pdf);

        String body = mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file)
                        .header("X-Adjuster-Id", "1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.filename").value("report.pdf"))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/v1/documents/{doc}/content", json.readTree(body).get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void retriedUploadStoresOneDocument() throws Exception {
        long id = newClaim("NEW", "0");
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4 a".getBytes());

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file)
                            .param("requestId", "upload-" + id).header("X-Adjuster-Id", "1"))
                    .andExpect(status().isCreated());
        }

        assertThat(fetch("/api/v1/claims/" + id + "/documents")).hasSize(1);
    }

    @Test
    void closedClaimRefusesNewDocuments() throws Exception {
        long id = newClaim("CLOSED", "0");
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4 a".getBytes());

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file).header("X-Adjuster-Id", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/documents")).isEmpty();
    }

    @Test
    void disguisedFileIsRejected() throws Exception {
        long id = newClaim("NEW", "0");
        var file = new MockMultipartFile("file", "photo.png", "image/png", "<html>".getBytes());

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file).header("X-Adjuster-Id", "1"))
                .andExpect(status().isBadRequest());
    }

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

        mvc.perform(post("/api/v1/messages/{m}/retry", message.get("id").asLong()).header("X-Adjuster-Id", "1"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    private void queue(long claimId, int repairerId, String requestId) throws Exception {
        mvc.perform(post("/api/v1/claims/{id}/messages", claimId).header("X-Adjuster-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"repairerId":%d,"body":"Please quote","requestId":"%s"}"""
                                .formatted(repairerId, requestId)))
                .andExpect(status().isAccepted());
    }
}
