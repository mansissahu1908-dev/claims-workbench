package com.protectyou.claims.document.controller;

import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.protectyou.claims.document.dto.DocumentResponse;
import com.protectyou.claims.document.dto.Download;
import com.protectyou.claims.document.service.DocumentService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class DocumentController {

    private final DocumentService service;

    DocumentController(DocumentService service) {
        this.service = service;
    }

    @GetMapping("/claims/{claimId}/documents")
    List<DocumentResponse> list(@PathVariable Long claimId, @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.list(claimId, user.adjusterId());
    }

    @PostMapping("/claims/{claimId}/documents")
    @ResponseStatus(HttpStatus.CREATED)
    DocumentResponse upload(@PathVariable Long claimId, @RequestParam("file") MultipartFile file,
            @RequestParam(value = "requestId", required = false) String requestId,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.upload(claimId, file, requestId, user.adjusterId());
    }

    @GetMapping("/documents/{id}/content")
    ResponseEntity<Resource> download(@PathVariable Long id, @AuthenticationPrincipal AdjusterPrincipal user) {
        Download download = service.download(id, user.adjusterId());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(download.content());
    }
}
