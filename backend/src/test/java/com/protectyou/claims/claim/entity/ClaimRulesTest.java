package com.protectyou.claims.claim.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.protectyou.claims.common.exception.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ClaimRulesTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static Claim claim(ClaimStatus status, String reserve, String paid) {
        return new Claim(status, new BigDecimal(reserve), new BigDecimal(paid));
    }

    @Test
    void newClaimCannotBeApprovedDirectly() {
        assertThatThrownBy(() -> claim(ClaimStatus.NEW, "0", "0").transitionTo(ClaimStatus.APPROVED, null, NOW))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectionNeedsAReason() {
        assertThatThrownBy(() -> claim(ClaimStatus.UNDER_REVIEW, "0", "0")
                .transitionTo(ClaimStatus.REJECTED, "  ", NOW))
                .hasMessageContaining("reason");
    }

    @Test
    void cannotCloseWhileExposureIsOutstanding() {
        assertThatThrownBy(() -> claim(ClaimStatus.APPROVED, "100", "40")
                .transitionTo(ClaimStatus.CLOSED, null, NOW))
                .hasMessageContaining("reserve");
    }

    @Test
    void paymentReducesOutstanding() {
        Claim claim = claim(ClaimStatus.APPROVED, "100.00", "0");
        claim.pay(new BigDecimal("30.00"), NOW);
        assertThat(claim.outstanding()).isEqualByComparingTo("70.00");
    }

    @Test
    void paymentCannotExceedOutstanding() {
        assertThatThrownBy(() -> claim(ClaimStatus.APPROVED, "100", "90").pay(new BigDecimal("10.01"), NOW))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void paymentNeedsApproval() {
        assertThatThrownBy(() -> claim(ClaimStatus.UNDER_REVIEW, "100", "0").pay(BigDecimal.ONE, NOW))
                .hasMessageContaining("APPROVED");
    }

    @Test
    void reserveCannotDropBelowPaid() {
        assertThatThrownBy(() -> claim(ClaimStatus.APPROVED, "100", "50").changeReserve(new BigDecimal("49"), NOW))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void reserveCannotChangeOnAClosedOrRejectedClaim() {
        for (ClaimStatus status : new ClaimStatus[] {ClaimStatus.CLOSED, ClaimStatus.REJECTED}) {
            assertThatThrownBy(() -> claim(status, "100", "100").changeReserve(new BigDecimal("200"), NOW))
                    .hasMessageContaining("reserve cannot change");
        }
    }

    @Test
    void reasonIsNeededToRequestInformationOrSendAClaimBack() {
        assertThatThrownBy(() -> claim(ClaimStatus.UNDER_REVIEW, "0", "0")
                .transitionTo(ClaimStatus.AWAITING_INFO, null, NOW))
                .hasMessageContaining("reason");
        for (ClaimStatus decided : new ClaimStatus[] {ClaimStatus.APPROVED, ClaimStatus.REJECTED,
                ClaimStatus.CLOSED}) {
            assertThatThrownBy(() -> claim(decided, "0", "0").transitionTo(ClaimStatus.UNDER_REVIEW, null, NOW))
                    .hasMessageContaining("reason");
        }
        // Picking a claim up, or resuming it once information arrives, needs none.
        for (ClaimStatus waiting : new ClaimStatus[] {ClaimStatus.NEW, ClaimStatus.AWAITING_INFO}) {
            assertThatCode(() -> claim(waiting, "0", "0").transitionTo(ClaimStatus.UNDER_REVIEW, null, NOW))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void zeroPaymentIsRefused() {
        assertThatThrownBy(() -> claim(ClaimStatus.APPROVED, "100", "0").pay(BigDecimal.ZERO, NOW))
                .hasMessageContaining("positive");
    }
}
