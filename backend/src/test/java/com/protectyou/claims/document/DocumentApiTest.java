package com.protectyou.claims.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.support.ApiTestSupport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class DocumentApiTest extends ApiTestSupport {

    @Test
    void uploadedDocumentCanBeDownloaded() throws Exception {
        long id = newClaim("NEW", "0");
        byte[] pdf = "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII);
        var file = new MockMultipartFile("file", "../../report.pdf", "application/pdf", pdf);

        String body = mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file)
                        )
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
                            .param("requestId", "upload-" + id))
                    .andExpect(status().isCreated());
        }

        assertThat(fetch("/api/v1/claims/" + id + "/documents")).hasSize(1);
    }

    @Test
    void closedClaimRefusesNewDocuments() throws Exception {
        long id = newClaim("CLOSED", "0");
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4 a".getBytes());

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RULE_VIOLATION"));
        assertThat(fetch("/api/v1/claims/" + id + "/documents")).isEmpty();
    }

    @Test
    void disguisedFileIsRejected() throws Exception {
        long id = newClaim("NEW", "0");
        var file = new MockMultipartFile("file", "photo.png", "image/png", "<html>".getBytes());

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadedFileIsStoredUnderAGeneratedKey() throws Exception {
        long id = newClaim("NEW", "0");
        byte[] pdf = "%PDF-1.4 stored".getBytes(StandardCharsets.US_ASCII);
        var file = new MockMultipartFile("file", "../../escape.pdf", "application/pdf", pdf);

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(file))
                .andExpect(status().isCreated());

        String key = jdbc.queryForObject("SELECT storage_key FROM claim_document WHERE claim_id = ?",
                String.class, id);
        assertThat(UUID.fromString(key).toString()).isEqualTo(key);
        assertThat(Path.of("target/test-documents", key)).hasBinaryContent(pdf);
    }

    @Test
    void pngAndJpegAreAcceptedAndTypedFromTheirContent() throws Exception {
        long id = newClaim("NEW", "0");
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10};
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};

        // The client claims a generic type; the stored type must come from the bytes.
        mvc.perform(multipart("/api/v1/claims/{id}/documents", id)
                        .file(new MockMultipartFile("file", "a.png", "application/octet-stream", png)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"));
        mvc.perform(multipart("/api/v1/claims/{id}/documents", id)
                        .file(new MockMultipartFile("file", "b.jpg", "application/octet-stream", jpeg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"));
    }

    @Test
    void reusedRequestIdWithAnotherFileIsRefused() throws Exception {
        long id = newClaim("NEW", "0");
        var first = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4 a".getBytes());
        var other = new MockMultipartFile("file", "b.pdf", "application/pdf", "%PDF-1.4 b".getBytes());

        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(first).param("requestId", "reuse-" + id))
                .andExpect(status().isCreated());
        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(other).param("requestId", "reuse-" + id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_REQUEST"));

        assertThat(fetch("/api/v1/claims/" + id + "/documents")).hasSize(1);
    }
}
