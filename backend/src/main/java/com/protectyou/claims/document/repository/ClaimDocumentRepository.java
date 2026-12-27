package com.protectyou.claims.document.repository;

import com.protectyou.claims.document.entity.ClaimDocument;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {

    List<ClaimDocument> findByClaimIdOrderByUploadedAtDescIdDesc(Long claimId);

    Optional<ClaimDocument> findByRequestId(String requestId);
}
