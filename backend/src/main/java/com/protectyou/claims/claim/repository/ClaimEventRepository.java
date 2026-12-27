package com.protectyou.claims.claim.repository;

import com.protectyou.claims.claim.entity.ClaimEvent;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimEventRepository extends JpaRepository<ClaimEvent, Long> {

    @EntityGraph(attributePaths = "actor")
    List<ClaimEvent> findByClaimIdOrderByOccurredAtDescIdDesc(Long claimId);
}
