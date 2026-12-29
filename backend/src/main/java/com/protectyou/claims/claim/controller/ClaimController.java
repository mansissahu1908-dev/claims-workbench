package com.protectyou.claims.claim.controller;

import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.protectyou.claims.claim.entity.ClaimStatus;
import com.protectyou.claims.claim.entity.PolicyType;
import com.protectyou.claims.claim.dto.CaseloadSummaryResponse;
import com.protectyou.claims.claim.dto.ClaimDetailResponse;
import com.protectyou.claims.claim.dto.ClaimFilter;
import com.protectyou.claims.claim.dto.ClaimSummaryResponse;
import com.protectyou.claims.claim.dto.EventResponse;
import com.protectyou.claims.claim.dto.PageResponse;
import com.protectyou.claims.claim.dto.PaymentRequest;
import com.protectyou.claims.claim.dto.ReserveChangeRequest;
import com.protectyou.claims.claim.dto.StatusChangeRequest;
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
    PageResponse<ClaimSummaryResponse> search(
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(required = false) String market,
            @RequestParam(required = false) PolicyType type,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "updatedAt,desc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.search(user.adjusterId(), new ClaimFilter(status, market, type, q), sort, page, size);
    }

    @GetMapping("/claims/summary")
    CaseloadSummaryResponse summary(@AuthenticationPrincipal AdjusterPrincipal user) {
        return service.caseload(user.adjusterId());
    }

    @GetMapping("/claims/{id}")
    ClaimDetailResponse detail(@PathVariable Long id, @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.detail(id, user.adjusterId());
    }

    @GetMapping("/claims/{id}/events")
    List<EventResponse> events(@PathVariable Long id, @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.timeline(id, user.adjusterId());
    }

    @PostMapping("/claims/{id}/status")
    ClaimDetailResponse status(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.changeStatus(id, body, user.adjusterId());
    }

    @PutMapping("/claims/{id}/reserve")
    ClaimDetailResponse reserve(@PathVariable Long id, @Valid @RequestBody ReserveChangeRequest body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.changeReserve(id, body, user.adjusterId());
    }

    @PostMapping("/claims/{id}/payments")
    ClaimDetailResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.pay(id, body, user.adjusterId());
    }
}
