package com.protectyou.claims.claim.controller;

import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.protectyou.claims.claim.domain.ClaimStatus;
import com.protectyou.claims.claim.domain.PolicyType;
import com.protectyou.claims.claim.dto.CaseloadSummary;
import com.protectyou.claims.claim.dto.ClaimDetail;
import com.protectyou.claims.claim.dto.ClaimFilter;
import com.protectyou.claims.claim.dto.ClaimSummary;
import com.protectyou.claims.claim.dto.EventView;
import com.protectyou.claims.claim.dto.PageView;
import com.protectyou.claims.claim.dto.PaymentRequest;
import com.protectyou.claims.claim.dto.ReserveChange;
import com.protectyou.claims.claim.dto.StatusChange;
import com.protectyou.claims.claim.service.ClaimService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ClaimController {

    private final ClaimService service;

    ClaimController(ClaimService service) {
        this.service = service;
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
        return service.search(new ClaimFilter(assigneeId, status, market, type, q), sort, page, size);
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
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.changeStatus(id, body, user.adjusterId());
    }

    @PutMapping("/claims/{id}/reserve")
    ClaimDetail reserve(@PathVariable Long id, @Valid @RequestBody ReserveChange body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.changeReserve(id, body, user.adjusterId());
    }

    @PostMapping("/claims/{id}/payments")
    ClaimDetail pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.pay(id, body, user.adjusterId());
    }
}
