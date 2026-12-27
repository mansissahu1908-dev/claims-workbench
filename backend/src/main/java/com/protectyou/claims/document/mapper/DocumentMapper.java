package com.protectyou.claims.document.mapper;

import com.protectyou.claims.document.dto.DocumentResponse;
import com.protectyou.claims.document.entity.ClaimDocument;
import org.springframework.stereotype.Component;

@Component
public class DocumentMapper {

    public DocumentResponse response(ClaimDocument d) {
        return new DocumentResponse(d.getId(), d.getFilename(), d.getContentType(), d.getSizeBytes(), d.getUploadedAt());
    }
}
