package com.protectyou.claims.messaging.service;

import com.protectyou.claims.messaging.dto.MessageResponse;
import com.protectyou.claims.messaging.dto.RepairerResponse;
import java.util.List;

public interface MessageService {

    List<RepairerResponse> repairers(String market);

    List<MessageResponse> list(Long claimId, Long actorId);

    /** Only records the message; the dispatcher delivers it. */
    MessageResponse queue(Long claimId, Long repairerId, String body, String requestId, Long actorId);

    MessageResponse retry(Long messageId, Long actorId);
}
