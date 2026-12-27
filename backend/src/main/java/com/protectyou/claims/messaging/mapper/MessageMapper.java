package com.protectyou.claims.messaging.mapper;

import com.protectyou.claims.messaging.dto.MessageResponse;
import com.protectyou.claims.messaging.dto.RepairerResponse;
import com.protectyou.claims.messaging.entity.Repairer;
import com.protectyou.claims.messaging.entity.RepairerMessage;
import org.springframework.stereotype.Component;

/** Turns entities into API responses. Call inside a transaction: relations load lazily. */
@Component
public class MessageMapper {

    public MessageResponse message(RepairerMessage m) {
        return new MessageResponse(m.getId(), m.getRepairer().getId(), m.getRepairer().getName(), m.getBody(),
                m.getStatus(), m.getAttempts(), m.getCreatedAt(), m.getSentAt());
    }

    public RepairerResponse repairer(Repairer r) {
        return new RepairerResponse(r.getId(), r.getName(), r.getMarket());
    }
}
