package com.protectyou.claims.claim;

import com.protectyou.claims.claim.ClaimDtos.AdjusterView;
import com.protectyou.claims.claim.ClaimDtos.CaseloadSummary;
import com.protectyou.claims.claim.ClaimDtos.ClaimDetail;
import com.protectyou.claims.claim.ClaimDtos.ClaimSummary;
import com.protectyou.claims.claim.ClaimDtos.ClaimantView;
import com.protectyou.claims.claim.ClaimDtos.EventView;
import com.protectyou.claims.claim.ClaimDtos.PageView;
import com.protectyou.claims.claim.ClaimDtos.PaymentRequest;
import com.protectyou.claims.claim.ClaimDtos.PolicyView;
import com.protectyou.claims.claim.ClaimDtos.ReserveChange;
import com.protectyou.claims.claim.ClaimDtos.StatusChange;
import com.protectyou.claims.common.ApiException;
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
public class ClaimService {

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
    private final ClaimActivity activity;
    private final Clock clock;
    private final Duration staleAfter;

    ClaimService(ClaimRepository claims, ClaimEventRepository events, PaymentRepository payments,
            ClaimActivity activity, Clock clock, @Value("${app.stale-after-days}") long staleAfterDays) {
        this.claims = claims;
        this.events = events;
        this.payments = payments;
        this.activity = activity;
        this.clock = clock;
        this.staleAfter = Duration.ofDays(staleAfterDays);
    }

    public record Filter(Long assigneeId, ClaimStatus status, String market, PolicyType type, String q) {
    }

    public PageView<ClaimSummary> search(Filter filter, String sort, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.validation("page must be 0 or more and size between 1 and 100.");
        }
        Page<Claim> result = claims.findAll(matching(filter), PageRequest.of(page, size, toSort(sort)));
        return new PageView<>(result.map(this::summary).getContent(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    public CaseloadSummary caseload(Long assigneeId) {
        List<ClaimRepository.Exposure> exposure = claims.exposure(OPEN, assigneeId);
        long open = exposure.stream().mapToLong(ClaimRepository.Exposure::claimCount).sum();
        return new CaseloadSummary(open, claims.countStale(OPEN, staleBefore(), assigneeId), exposure);
    }

    public ClaimDetail detail(Long id) {
        return toDetail(activity.claim(id));
    }

    public List<EventView> timeline(Long id) {
        activity.claim(id);
        return events.findByClaimIdOrderByOccurredAtDescIdDesc(id).stream()
                .map(e -> new EventView(e.getId(), e.getType(), e.getDetail(),
                        e.getActor() == null ? "System" : e.getActor().getName(), e.getOccurredAt()))
                .toList();
    }

    @Transactional
    public ClaimDetail changeStatus(Long id, StatusChange change, Long actorId) {
        Adjuster actor = activity.adjuster(actorId);
        Claim claim = loadForUpdate(id, change.expectedVersion());
        ClaimStatus from = claim.getStatus();
        claim.transitionTo(change.toStatus(), change.reason(), clock.instant());
        String reason = change.reason() == null || change.reason().isBlank() ? "" : ": " + change.reason().strip();
        activity.log(id, "STATUS_CHANGED", from + " → " + claim.getStatus() + reason, actor);
        return flushed(claim);
    }

    @Transactional
    public ClaimDetail changeReserve(Long id, ReserveChange change, Long actorId) {
        Adjuster actor = activity.adjuster(actorId);
        Claim claim = loadForUpdate(id, change.expectedVersion());
        String previous = claim.getReserveAmount().toPlainString();
        claim.changeReserve(change.amount(), clock.instant());
        activity.log(id, "RESERVE_CHANGED", claim.getCurrency() + " " + previous + " → "
                + change.amount().toPlainString() + ": " + change.reason().strip(), actor);
        return flushed(claim);
    }

    @Transactional
    public ClaimDetail pay(Long id, PaymentRequest request, Long actorId) {
        Adjuster actor = activity.adjuster(actorId);
        // A retry carries the old version, so look for the earlier success before checking it.
        Payment existing = payments.findByRequestId(request.requestId()).orElse(null);
        if (existing != null) {
            if (!existing.getClaimId().equals(id) || existing.getAmount().compareTo(request.amount()) != 0) {
                throw ApiException.duplicateRequest();
            }
            return detail(id);
        }
        Claim claim = loadForUpdate(id, request.expectedVersion());
        claim.pay(request.amount(), clock.instant());
        payments.save(new Payment(id, request.amount(), request.reference().strip(), request.requestId(),
                clock.instant()));
        activity.log(id, "PAYMENT_RECORDED", claim.getCurrency() + " " + request.amount().toPlainString()
                + " (" + request.reference().strip() + ")", actor);
        return flushed(claim);
    }

    private Claim loadForUpdate(Long id, long expectedVersion) {
        Claim claim = activity.claim(id);
        if (claim.getVersion() != expectedVersion) {
            throw ApiException.staleClaim();
        }
        return claim;
    }

    /** Flush first so the response carries the new version. */
    private ClaimDetail flushed(Claim claim) {
        claims.flush();
        return toDetail(claim);
    }

    private Instant staleBefore() {
        return clock.instant().minus(staleAfter);
    }

    private boolean isStale(Claim claim) {
        return claim.getStatus().isOpen() && claim.getUpdatedAt().isBefore(staleBefore());
    }

    private ClaimSummary summary(Claim c) {
        Policy p = c.getPolicy();
        return new ClaimSummary(c.getId(), c.getClaimNumber(), p.getHolder().getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), isStale(c));
    }

    private ClaimDetail toDetail(Claim c) {
        Policy p = c.getPolicy();
        Claimant holder = p.getHolder();
        return new ClaimDetail(c.getId(), c.getClaimNumber(), holder.getName(), p.getType(), p.getMarket(),
                c.getStatus(), c.getPriority(), c.getCurrency(), c.outstanding(), c.getReportedAt(),
                c.getUpdatedAt(), isStale(c), c.getVersion(), c.getLossDate(), c.getDescription(),
                c.getReserveAmount(), c.getPaidAmount(),
                new AdjusterView(c.getAssignee().getId(), c.getAssignee().getName()),
                new ClaimantView(holder.getName(), holder.getEmail(), holder.getPhone()),
                new PolicyView(p.getPolicyNumber(), p.getType(), p.getStartDate(), p.getEndDate()),
                c.getStatus().allowedNext());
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

    private static Specification<Claim> matching(Filter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (f.assigneeId() != null) {
                where.add(cb.equal(root.get("assignee").get("id"), f.assigneeId()));
            }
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
