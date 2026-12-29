package com.protectyou.claims.claim.service;

import com.protectyou.claims.adjuster.service.AdjusterService;
import com.protectyou.claims.claim.entity.Claim;
import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.entity.Payment;
import com.protectyou.claims.claim.dto.CaseloadSummaryResponse;
import com.protectyou.claims.claim.dto.ClaimDetailResponse;
import com.protectyou.claims.claim.dto.ClaimFilter;
import com.protectyou.claims.claim.dto.ClaimSummaryResponse;
import com.protectyou.claims.claim.dto.EventResponse;
import com.protectyou.claims.claim.dto.ExposureResponse;
import com.protectyou.claims.claim.dto.PageResponse;
import com.protectyou.claims.claim.dto.PaymentRequest;
import com.protectyou.claims.claim.dto.ReserveChangeRequest;
import com.protectyou.claims.claim.dto.StatusChangeRequest;
import com.protectyou.claims.claim.mapper.ClaimMapper;
import com.protectyou.claims.claim.repository.ClaimEventRepository;
import com.protectyou.claims.claim.repository.ClaimRepository;
import com.protectyou.claims.claim.repository.PaymentRepository;
import com.protectyou.claims.common.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ClaimServiceImpl implements ClaimService {

    private static final Map<String, String> SORTS = Map.of(
            "updatedAt", "updatedAt",
            "reportedAt", "reportedAt",
            "priority", "priorityRank",
            "outstanding", "outstandingSort");

    private static final List<ClaimStatus> OPEN =
            Arrays.stream(ClaimStatus.values()).filter(ClaimStatus::isOpen).toList();

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final PaymentRepository payments;
    private final ClaimActivityService activity;
    private final ClaimAccess access;
    private final AdjusterService adjusters;
    private final ClaimMapper mapper;
    private final Clock clock;
    private final Duration staleAfter;

    ClaimServiceImpl(ClaimRepository claims, ClaimEventRepository events, PaymentRepository payments,
            ClaimActivityService activity, ClaimAccess access, AdjusterService adjusters, ClaimMapper mapper, Clock clock, @Value("${app.stale-after-days}") long staleAfterDays) {
        this.claims = claims;
        this.events = events;
        this.payments = payments;
        this.activity = activity;
        this.access = access;
        this.adjusters = adjusters;
        this.mapper = mapper;
        this.clock = clock;
        this.staleAfter = Duration.ofDays(staleAfterDays);
    }

    @Override
    public PageResponse<ClaimSummaryResponse> search(Long actorId, ClaimFilter filter, String sort, int page,
            int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.validation("page must be 0 or more and size between 1 and 100.");
        }
        Page<Claim> result = claims.findAll(matching(actorId, filter), PageRequest.of(page, size, toSort(sort)));
        return new PageResponse<>(result.map(c -> mapper.summary(c, isStale(c))).getContent(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public CaseloadSummaryResponse caseload(Long actorId) {
        List<ExposureResponse> exposure = claims.exposure(OPEN, actorId).stream()
                .map(e -> new ExposureResponse(e.currency(), e.outstanding(), e.claimCount()))
                .toList();
        long open = exposure.stream().mapToLong(ExposureResponse::claimCount).sum();
        return new CaseloadSummaryResponse(open, claims.countStale(OPEN, staleBefore(), actorId), exposure);
    }

    @Override
    public ClaimDetailResponse detail(Long id, Long actorId) {
        return toDetail(access.require(id, actorId));
    }

    @Override
    public List<EventResponse> timeline(Long id, Long actorId) {
        access.require(id, actorId);
        return events.findByClaimIdOrderByOccurredAtDescIdDesc(id).stream()
                .map(mapper::event)
                .toList();
    }

    @Override
    @Transactional
    public ClaimDetailResponse changeStatus(Long id, StatusChangeRequest change, Long actorId) {
        adjusters.require(actorId);
        Claim claim = loadForUpdate(id, change.expectedVersion(), actorId);
        ClaimStatus from = claim.getStatus();
        claim.transitionTo(change.toStatus(), change.reason(), clock.instant());
        String reason = change.reason() == null || change.reason().isBlank() ? "" : ": " + change.reason().strip();
        activity.log(id, "STATUS_CHANGED", from + " → " + claim.getStatus() + reason, actorId);
        return flushed(claim);
    }

    @Override
    @Transactional
    public ClaimDetailResponse changeReserve(Long id, ReserveChangeRequest change, Long actorId) {
        adjusters.require(actorId);
        Claim claim = loadForUpdate(id, change.expectedVersion(), actorId);
        String previous = claim.getReserveAmount().toPlainString();
        claim.changeReserve(change.amount(), clock.instant());
        activity.log(id, "RESERVE_CHANGED", claim.getCurrency() + " " + previous + " → "
                + change.amount().toPlainString() + ": " + change.reason().strip(), actorId);
        return flushed(claim);
    }

    @Override
    @Transactional
    public ClaimDetailResponse pay(Long id, PaymentRequest request, Long actorId) {
        adjusters.require(actorId);
        // Ownership first, so nothing below can reveal anything about another adjuster's claim.
        access.require(id, actorId);
        // A retry carries the old version, so look for the earlier success before checking it.
        Payment existing = payments.findByRequestId(request.requestId()).orElse(null);
        if (existing != null) {
            if (!existing.getClaimId().equals(id) || existing.getAmount().compareTo(request.amount()) != 0
                    || !existing.getReference().equals(request.reference().strip())) {
                throw ApiException.duplicateRequest();
            }
            return detail(id, actorId);
        }
        Claim claim = loadForUpdate(id, request.expectedVersion(), actorId);
        claim.pay(request.amount(), clock.instant());
        payments.save(new Payment(id, request.amount(), request.reference().strip(), request.requestId(),
                clock.instant()));
        activity.log(id, "PAYMENT_RECORDED", claim.getCurrency() + " " + request.amount().toPlainString()
                + " (" + request.reference().strip() + ")", actorId);
        return flushed(claim);
    }

    private Claim loadForUpdate(Long id, long expectedVersion, Long actorId) {
        Claim claim = access.require(id, actorId);
        if (claim.getVersion() != expectedVersion) {
            throw ApiException.staleClaim();
        }
        return claim;
    }

    private ClaimDetailResponse toDetail(Claim claim) {
        return mapper.detail(claim, isStale(claim));
    }

    /** Flush first so the response carries the new version. */
    private ClaimDetailResponse flushed(Claim claim) {
        claims.flush();
        return toDetail(claim);
    }

    private Instant staleBefore() {
        return clock.instant().minus(staleAfter);
    }

    private boolean isStale(Claim claim) {
        return claim.getStatus().isOpen() && claim.getUpdatedAt().isBefore(staleBefore());
    }

    private static Sort toSort(String sort) {
        String[] parts = sort.split(",", 2);
        String property = SORTS.get(parts[0]);
        if (property == null) {
            throw ApiException.validation("sort must be one of " + SORTS.keySet());
        }
        Sort.Direction direction = parts.length == 2 && parts[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property).and(Sort.by("id"));
    }

    private static Specification<Claim> matching(Long adjusterId, ClaimFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("assignee").get("id"), adjusterId));
            if (f.status() != null) {
                where.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.market() != null && !f.market().isBlank()) {
                where.add(cb.equal(root.get("policy").get("market"), f.market()));
            }
            if (f.type() != null) {
                where.add(cb.equal(root.get("policy").get("type"), f.type()));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().strip().toLowerCase()
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("claimNumber")), like, '\\'),
                        cb.like(cb.lower(root.get("policy").get("holder").get("name")), like, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
