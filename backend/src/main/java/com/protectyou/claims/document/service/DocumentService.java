package com.protectyou.claims.document.service;

import com.protectyou.claims.document.dto.DocumentResponse;
import com.protectyou.claims.document.dto.Download;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentService {

    List<DocumentResponse> list(Long claimId, Long actorId);

    DocumentResponse upload(Long claimId, MultipartFile file, String requestId, Long actorId);

    Download download(Long documentId, Long actorId);
}
