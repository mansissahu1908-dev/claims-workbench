package com.protectyou.claims.messaging.repository;

import com.protectyou.claims.messaging.domain.RepairerMessage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairerMessageRepository extends JpaRepository<RepairerMessage, Long> {

    List<RepairerMessage> findByClaimIdOrderByCreatedAtDescIdDesc(Long claimId);

    Optional<RepairerMessage> findByRequestId(String requestId);

    List<RepairerMessage> findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
            RepairerMessage.Status status, Instant now);
}
