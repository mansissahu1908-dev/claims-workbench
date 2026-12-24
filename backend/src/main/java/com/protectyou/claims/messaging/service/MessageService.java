package com.protectyou.claims.messaging.service;

import com.protectyou.claims.adjuster.service.AdjusterService;
import com.protectyou.claims.claim.dto.ClaimContext;
import com.protectyou.claims.claim.service.ClaimActivity;
import com.protectyou.claims.common.exception.ApiException;
import com.protectyou.claims.messaging.domain.Repairer;
import com.protectyou.claims.messaging.domain.RepairerMessage;
import com.protectyou.claims.messaging.dto.MessageView;
import com.protectyou.claims.messaging.dto.RepairerView;
import com.protectyou.claims.messaging.repository.RepairerMessageRepository;
import com.protectyou.claims.messaging.repository.RepairerRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MessageService {

    private final RepairerMessageRepository messages;
    private final RepairerRepository repairers;
    private final ClaimActivity activity;
    private final AdjusterService adjusters;
    private final Clock clock;

    MessageService(RepairerMessageRepository messages, RepairerRepository repairers, ClaimActivity activity,
            AdjusterService adjusters, Clock clock) {
        this.messages = messages;
        this.repairers = repairers;
        this.activity = activity;
        this.adjusters = adjusters;
        this.clock = clock;
    }

    public List<RepairerView> repairers(String market) {
        List<Repairer> found = market == null ? repairers.findAll() : repairers.findByMarketOrderByName(market);
        return found.stream().map(r -> new RepairerView(r.getId(), r.getName(), r.getMarket())).toList();
    }

    public List<MessageView> list(Long claimId) {
        activity.requireExists(claimId);
        return messages.findByClaimIdOrderByCreatedAtDescIdDesc(claimId).stream()
                .map(MessageService::view)
                .toList();
    }

    /** Only records the message; the dispatcher delivers it. */
    @Transactional
    public MessageView queue(Long claimId, Long repairerId, String body, String requestId, Long actorId) {
        adjusters.require(actorId);
        RepairerMessage existing = messages.findByRequestId(requestId).orElse(null);
        if (existing != null) {
            if (!existing.getClaimId().equals(claimId) || !existing.getRepairer().getId().equals(repairerId)
                    || !existing.getBody().equals(body)) {
                throw ApiException.duplicateRequest();
            }
            return view(existing);
        }
        ClaimContext claim = activity.context(claimId);
        Repairer repairer = repairers.findById(repairerId)
                .orElseThrow(() -> ApiException.notFound("Repairer", repairerId));
        if (claim.closed()) {
            throw ApiException.rule("Messages cannot be sent on a CLOSED claim.");
        }
        if (!repairer.getMarket().equals(claim.market())) {
            throw ApiException.rule("The repairer does not operate in this claim's market.");
        }
        RepairerMessage saved = messages.save(
                new RepairerMessage(claimId, repairer, body, requestId, actorId, clock.instant()));
        activity.logActivity(claimId, "MESSAGE_QUEUED", "To " + repairer.getName(), actorId);
        return view(saved);
    }

    @Transactional
    public MessageView retry(Long messageId, Long actorId) {
        adjusters.require(actorId);
        RepairerMessage message = messages.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("Message", messageId));
        if (message.getStatus() != RepairerMessage.Status.FAILED) {
            throw ApiException.rule("Only FAILED messages can be retried.");
        }
        message.requeue(clock.instant());
        activity.logActivity(message.getClaimId(), "MESSAGE_RETRIED",
                "To " + message.getRepairer().getName(), actorId);
        return view(message);
    }

    private static MessageView view(RepairerMessage m) {
        return new MessageView(m.getId(), m.getRepairer().getId(), m.getRepairer().getName(), m.getBody(),
                m.getStatus(), m.getAttempts(), m.getCreatedAt(), m.getSentAt());
    }
}
