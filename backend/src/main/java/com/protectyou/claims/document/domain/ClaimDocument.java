package com.protectyou.claims.document.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class ClaimDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    private String filename;
    private String contentType;
    private long sizeBytes;
    private String storageKey;
    private Long uploadedBy;
    private Instant uploadedAt;
    private String requestId;

    protected ClaimDocument() {
    }

    public ClaimDocument(Long claimId, String filename, String contentType, long sizeBytes, String storageKey,
            Long uploadedBy, Instant uploadedAt, String requestId) {
        this.claimId = claimId;
        this.filename = filename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = uploadedAt;
        this.requestId = requestId;
    }

    public Long getClaimId() {
        return claimId;
    }

    public Long getId() {
        return id;
    }

    public String getFilename() {
        return filename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
