package com.protectyou.claims.messaging.gateway;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ResilientRepairerGatewayTest {

    private static ResilientRepairerGateway gateway(RepairerGateway partner, Duration timeout) {
        return new ResilientRepairerGateway(partner, timeout, 2, 4, 2, 50, Duration.ofMinutes(1));
    }

    @Test
    void slowPartnerIsCutOff() {
        RepairerGateway hangs = (id, to, body) -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        assertThatThrownBy(() -> gateway(hangs, Duration.ofMillis(100)).send(1, "a@x", "hi"))
                .hasMessageContaining("TimeoutException");
    }

    @Test
    void circuitOpensForTheFailingPartnerOnly() {
        RepairerGateway partner = mock(RepairerGateway.class);
        doThrow(new IllegalStateException("down")).when(partner).send(anyLong(), eq("down@x"), anyString());
        var gateway = gateway(partner, Duration.ofSeconds(1));

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> gateway.send(1, "down@x", "hi")).isInstanceOf(IllegalStateException.class);
        }
        assertThatThrownBy(() -> gateway.send(1, "down@x", "hi")).isInstanceOf(PartnerUnavailableException.class);

        verify(partner, times(2)).send(1, "down@x", "hi");
        assertThatCode(() -> gateway.send(2, "up@x", "hi")).doesNotThrowAnyException();
    }
}
