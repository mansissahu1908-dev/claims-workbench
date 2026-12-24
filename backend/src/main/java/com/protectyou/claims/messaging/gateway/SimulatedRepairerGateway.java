package com.protectyou.claims.messaging.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Logs instead of sending. For demonstration, addresses at unreliable.example always fail and
 * addresses at slow.example never answer in time.
 */
@Component
class SimulatedRepairerGateway implements RepairerGateway {

    private static final Logger log = LoggerFactory.getLogger(SimulatedRepairerGateway.class);

    @Override
    public void send(long messageId, String to, String body) {
        if (to.endsWith("@unreliable.example")) {
            throw new IllegalStateException("Simulated partner outage");
        }
        if (to.endsWith("@slow.example")) {
            hang();
        }
        log.info("Simulated delivery of message {}", messageId);
    }

    private static void hang() {
        try {
            Thread.sleep(60_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Simulated partner call interrupted", e);
        }
    }
}
