package com.protectyou.claims.claim;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Request and response shapes of the public API. Entities never leave the service layer. */
public final class ClaimDtos {

    private ClaimDtos() {
    }

    public record StatusChange(
            @NotNull ClaimStatus toStatus,
            @Size(max = 500) String reason,
            @NotNull Long expectedVersion) {
    }

    public record ReserveChange(
            @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 500) String reason,
            @NotNull Long expectedVersion) {
    }

    public record PaymentRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 100) String reference,
            @NotBlank @Size(max = 64) String requestId,
            @NotNull Long expectedVersion) {
    }

    public record AdjusterView(Long id, String name) {
    }

    public record ClaimSummary(Long id, String claimNumber, String claimantName, PolicyType type, String market,
            ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
            Instant reportedAt, Instant updatedAt, boolean stale) {
    }

    public record ClaimantView(String name, String email, String phone) {
    }

    public record PolicyView(String policyNumber, PolicyType type, LocalDate startDate, LocalDate endDate) {
    }

    public record ClaimDetail(Long id, String claimNumber, String claimantName, PolicyType type, String market,
            ClaimStatus status, Priority priority, String currency, BigDecimal outstanding,
            Instant reportedAt, Instant updatedAt, boolean stale,
            long version, LocalDate lossDate, String description, BigDecimal reserve, BigDecimal paid,
            AdjusterView assignee, ClaimantView claimant, PolicyView policy,
            Set<ClaimStatus> allowedTransitions) {
    }

    public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    }

    public record CaseloadSummary(long openCount, long staleCount, List<ClaimRepository.Exposure> exposure) {
    }

    public record EventView(Long id, String type, String detail, String actor, Instant occurredAt) {
    }
}
