package com.protectyou.claims.claim.repository;

import com.protectyou.claims.claim.entity.Claim;
import com.protectyou.claims.claim.entity.ClaimStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ClaimRepository extends JpaRepository<Claim, Long>, JpaSpecificationExecutor<Claim> {

    @Override
    @EntityGraph(attributePaths = {"policy", "policy.holder"})
    Page<Claim> findAll(Specification<Claim> spec, Pageable pageable);

    Optional<Claim> findByIdAndAssigneeId(Long id, Long assigneeId);

    boolean existsByIdAndAssigneeId(Long id, Long assigneeId);

    record Exposure(String currency, BigDecimal outstanding, long claimCount) {
    }

    @Query("""
            select new com.protectyou.claims.claim.repository.ClaimRepository$Exposure(
                c.currency, sum(c.reserveAmount - c.paidAmount), count(c))
            from Claim c
            where c.status in :open and c.assignee.id = :assigneeId
            group by c.currency order by c.currency
            """)
    List<Exposure> exposure(Collection<ClaimStatus> open, Long assigneeId);

    @Query("""
            select count(c) from Claim c
            where c.status in :open and c.updatedAt < :before
              and c.assignee.id = :assigneeId
            """)
    long countStale(Collection<ClaimStatus> open, Instant before, Long assigneeId);

    /**
     * Records activity (document, message) without bumping the version, so editors are not blocked.
     * The update locks the row, so it cannot interleave with closing the claim. Returns 0 if closed.
     */
    @Modifying
    @Query("""
            update Claim c set c.updatedAt = :now
            where c.id = :id and c.status <> com.protectyou.claims.claim.entity.ClaimStatus.CLOSED
            """)
    int touchUnlessClosed(Long id, Instant now);
}
