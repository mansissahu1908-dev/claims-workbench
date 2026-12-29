package com.protectyou.claims.document.service;

import com.protectyou.claims.adjuster.service.AdjusterService;
import com.protectyou.claims.claim.service.ClaimActivityService;
import com.protectyou.claims.common.exception.ApiException;
import com.protectyou.claims.document.entity.ClaimDocument;
import com.protectyou.claims.document.mapper.DocumentMapper;
import com.protectyou.claims.document.dto.DocumentResponse;
import com.protectyou.claims.document.dto.Download;
import com.protectyou.claims.document.repository.ClaimDocumentRepository;
import com.protectyou.claims.document.storage.DocumentStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class DocumentServiceImpl implements DocumentService {

    private final ClaimDocumentRepository documents;
    private final DocumentStorage storage;
    private final ClaimActivityService activity;
    private final AdjusterService adjusters;
    private final DocumentMapper mapper;
    private final Clock clock;

    DocumentServiceImpl(ClaimDocumentRepository documents, DocumentStorage storage, ClaimActivityService activity,
            AdjusterService adjusters, DocumentMapper mapper, Clock clock) {
        this.documents = documents;
        this.storage = storage;
        this.activity = activity;
        this.adjusters = adjusters;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public List<DocumentResponse> list(Long claimId, Long actorId) {
        activity.requireAccess(claimId, actorId);
        return documents.findByClaimIdOrderByUploadedAtDescIdDesc(claimId).stream()
                .map(mapper::response)
                .toList();
    }

    @Override
    @Transactional
    public DocumentResponse upload(Long claimId, MultipartFile file, String requestId, Long actorId) {
        adjusters.require(actorId);
        activity.requireAccess(claimId, actorId);
        byte[] content = bytes(file);
        String contentType = sniff(content);
        String filename = safeName(file.getOriginalFilename());

        if (requestId != null) {
            if (requestId.length() > 64) {
                throw ApiException.validation("requestId must be 64 characters or fewer.");
            }
            ClaimDocument existing = documents.findByRequestId(requestId).orElse(null);
            if (existing != null) {
                if (!existing.getClaimId().equals(claimId) || !existing.getFilename().equals(filename)
                        || existing.getSizeBytes() != content.length) {
                    throw ApiException.duplicateRequest();
                }
                return mapper.response(existing);
            }
        }

        if (activity.context(claimId, actorId).closed()) {
            throw ApiException.rule("Documents cannot be added to a CLOSED claim.");
        }

        String key = storage.save(content);
        deleteOnRollback(key);
        ClaimDocument saved = documents.save(new ClaimDocument(claimId, filename, contentType, content.length,
                key, actorId, clock.instant(), requestId));
        activity.logActivity(claimId, "DOCUMENT_UPLOADED", filename, actorId);
        return mapper.response(saved);
    }

    @Override
    public Download download(Long documentId, Long actorId) {
        ClaimDocument doc = documents.findById(documentId)
                .filter(d -> activity.canAccess(d.getClaimId(), actorId))
                .orElseThrow(() -> ApiException.notFound("Document", documentId));
        Resource content = storage.load(doc.getStorageKey());
        if (!content.exists()) {
            throw ApiException.notFound("File for document", documentId);
        }
        return new Download(doc.getFilename(), doc.getContentType(), content);
    }

    private void deleteOnRollback(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storage.delete(key);
                }
            }
        });
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Decides the type from the file's own bytes; the client's Content-Type is not trusted. */
    private static String sniff(byte[] b) {
        if (startsWith(b, '%', 'P', 'D', 'F')) {
            return "application/pdf";
        }
        if (startsWith(b, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (startsWith(b, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        throw ApiException.validation("Only PDF, PNG and JPEG files are accepted.");
    }

    private static boolean startsWith(byte[] content, int... magic) {
        if (content.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if ((content[i] & 0xFF) != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private static String safeName(String original) {
        String name = original == null ? "" : original.substring(Math.max(
                original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        name = name.replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            return "document";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }
}
