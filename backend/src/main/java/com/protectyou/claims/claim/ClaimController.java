package com.protectyou.claims.claim;

import com.protectyou.claims.claim.ClaimDtos.AdjusterView;
import com.protectyou.claims.claim.ClaimDtos.CaseloadSummary;
import com.protectyou.claims.claim.ClaimDtos.ClaimDetail;
import com.protectyou.claims.claim.ClaimDtos.ClaimSummary;
import com.protectyou.claims.claim.ClaimDtos.EventView;
import com.protectyou.claims.claim.ClaimDtos.PageView;
import com.protectyou.claims.claim.ClaimDtos.PaymentRequest;
import com.protectyou.claims.claim.ClaimDtos.ReserveChange;
import com.protectyou.claims.claim.ClaimDtos.StatusChange;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ClaimController {

    private final ClaimService service;
    private final AdjusterRepository adjusters;

    ClaimController(ClaimService service, AdjusterRepository adjusters) {
        this.service = service;
        this.adjusters = adjusters;
    }

    @GetMapping("/adjusters")
    List<AdjusterView> adjusters() {
        return adjusters.findAll().stream().map(a -> new AdjusterView(a.getId(), a.getName())).toList();
    }

    @GetMapping("/claims")
    PageView<ClaimSummary> search(
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(required = false) String market,
            @RequestParam(required = false) PolicyType type,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "updatedAt,desc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(new ClaimService.Filter(assigneeId, status, market, type, q), sort, page, size);
    }

    @GetMapping("/claims/summary")
    CaseloadSummary summary(@RequestParam(required = false) Long assigneeId) {
        return service.caseload(assigneeId);
    }

    @GetMapping("/claims/{id}")
    ClaimDetail detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @GetMapping("/claims/{id}/events")
    List<EventView> events(@PathVariable Long id) {
        return service.timeline(id);
    }

    @PostMapping("/claims/{id}/status")
    ClaimDetail status(@PathVariable Long id, @Valid @RequestBody StatusChange body,
            @RequestHeader("X-Adjuster-Id") Long actorId) {
        return service.changeStatus(id, body, actorId);
    }

    @PutMapping("/claims/{id}/reserve")
    ClaimDetail reserve(@PathVariable Long id, @Valid @RequestBody ReserveChange body,
            @RequestHeader("X-Adjuster-Id") Long actorId) {
        return service.changeReserve(id, body, actorId);
    }

    @PostMapping("/claims/{id}/payments")
    ClaimDetail pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest body,
            @RequestHeader("X-Adjuster-Id") Long actorId) {
        return service.pay(id, body, actorId);
    }
}
