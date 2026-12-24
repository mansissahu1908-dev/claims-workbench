package com.protectyou.claims.document.dto;

import org.springframework.core.io.Resource;

public record Download(String filename, String contentType, Resource content) {
}
