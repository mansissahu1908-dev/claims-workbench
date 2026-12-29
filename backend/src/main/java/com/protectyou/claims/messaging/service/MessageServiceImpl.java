package com.protectyou.claims.messaging.service;

import com.protectyou.claims.adjuster.service.AdjusterService;
import com.protectyou.claims.claim.dto.ClaimContext;
import com.protectyou.claims.claim.service.ClaimActivityService;
import com.protectyou.claims.common.exception.ApiException;
import com.protectyou.claims.messaging.entity.Repairer;
import com.protectyou.claims.messaging.entity.RepairerMessage;
import com.protectyou.claims.messaging.mapper.MessageMapper;
import com.protectyou.claims.messaging.dto.MessageResponse;
import com.protectyou.claims.messaging.dto.RepairerResponse;
import com.protectyou.claims.messaging.repository.RepairerMessageRepository;
import com.protectyou.claims.messaging.repository.RepairerRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MessageServiceImpl implements MessageService {

    private final RepairerMessageRepository messages;
    private final RepairerRepository repairers;
    private final ClaimActivityService activity;
    private final AdjusterService adjusters;
    private final MessageMapper mapper;
    private final Clock clock;

    MessageServiceImpl(RepairerMessageRepository messages, RepairerRepository repairers, ClaimActivityService activity,
            AdjusterService adjusters, MessageMapper mapper, Clock clock) {
        this.messages = messages;
        this.repairers = repairers;
        this.activity = activity;
        this.adjusters = adjusters;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public List<RepairerResponse> repairers(String market) {
        List<Repairer> found = market == null ? repairers.findAll() : repairers.findByMarketOrderByName(market);
        return found.stream().map(mapper::repairer).toList();
    }

    @Override
    public List<MessageResponse> list(Long claimId, Long actorId) {
        activity.requireAccess(claimId, actorId);
        return messages.findByClaimIdOrderByCreatedAtDescIdDesc(claimId).stream()
                .map(mapper::message)
                .toList();
    }

    /** Only records the message; the dispatcher delivers it. */
    @Override
    @Transactional
    public MessageResponse queue(Long claimId, Long repairerId, String body, String requestId, Long actorId) {
        adjusters.require(actorId);
        activity.requireAccess(claimId, actorId);
        RepairerMessage existing = messages.findByRequestId(requestId).orElse(null);
        if (existing != null) {
            if (!existing.getClaimId().equals(claimId) || !existing.getRepairer().getId().equals(repairerId)
                    || !existing.getBody().equals(body)) {
                throw ApiException.duplicateRequest();
            }
            return mapper.message(existing);
        }
        ClaimContext claim = activity.context(claimId, actorId);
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
        return mapper.message(saved);
    }

    @Override
    @Transactional
    public MessageResponse retry(Long messageId, Long actorId) {
        adjusters.require(actorId);
        RepairerMessage message = messages.findById(messageId)
                .filter(m -> activity.canAccess(m.getClaimId(), actorId))
                .orElseThrow(() -> ApiException.notFound("Message", messageId));
        if (message.getStatus() != RepairerMessage.Status.FAILED) {
            throw ApiException.rule("Only FAILED messages can be retried.");
        }
        message.requeue(clock.instant());
        activity.logActivity(message.getClaimId(), "MESSAGE_RETRIED",
                "To " + message.getRepairer().getName(), actorId);
        return mapper.message(message);
    }
}
