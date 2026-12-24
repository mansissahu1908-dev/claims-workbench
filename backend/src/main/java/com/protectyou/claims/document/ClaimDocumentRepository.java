package com.protectyou.claims.document;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {

    List<ClaimDocument> findByClaimIdOrderByUploadedAtDescIdDesc(Long claimId);
}
