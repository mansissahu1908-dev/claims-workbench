package com.protectyou.claims.document.dto;

import java.time.Instant;

public record DocumentView(Long id, String filename, String contentType, long sizeBytes, Instant uploadedAt) {
}
