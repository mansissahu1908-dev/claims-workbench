package com.protectyou.claims.claim.service;

import com.protectyou.claims.claim.dto.CaseloadSummaryResponse;
import com.protectyou.claims.claim.dto.ClaimDetailResponse;
import com.protectyou.claims.claim.dto.ClaimFilter;
import com.protectyou.claims.claim.dto.ClaimSummaryResponse;
import com.protectyou.claims.claim.dto.EventResponse;
import com.protectyou.claims.claim.dto.PageResponse;
import com.protectyou.claims.claim.dto.PaymentRequest;
import com.protectyou.claims.claim.dto.ReserveChangeRequest;
import com.protectyou.claims.claim.dto.StatusChangeRequest;
import java.util.List;

public interface ClaimService {

    PageResponse<ClaimSummaryResponse> search(ClaimFilter filter, String sort, int page, int size);

    CaseloadSummaryResponse caseload(Long assigneeId);

    ClaimDetailResponse detail(Long id);

    List<EventResponse> timeline(Long id);

    ClaimDetailResponse changeStatus(Long id, StatusChangeRequest change, Long actorId);

    ClaimDetailResponse changeReserve(Long id, ReserveChangeRequest change, Long actorId);

    ClaimDetailResponse pay(Long id, PaymentRequest request, Long actorId);
}
