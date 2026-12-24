package com.protectyou.claims.messaging.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Logs instead of sending. Addresses at unreliable.example always fail, to show the retry path. */
@Component
class SimulatedRepairerGateway implements RepairerGateway {

    private static final Logger log = LoggerFactory.getLogger(SimulatedRepairerGateway.class);

    @Override
    public void send(long messageId, String to, String body) {
        if (to.endsWith("@unreliable.example")) {
            throw new IllegalStateException("Simulated partner outage");
        }
        log.info("Simulated delivery of message {}", messageId);
    }
}
