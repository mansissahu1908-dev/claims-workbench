package com.protectyou.claims.messaging.gateway;

/** Port to the partner channel. {@code messageId} lets a partner discard duplicates. */
public interface RepairerGateway {

    void send(long messageId, String to, String body);
}
