package com.protectyou.claims.messaging.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.protectyou.claims.claim.service.ClaimActivityService;
import com.protectyou.claims.messaging.entity.RepairerMessage;
import com.protectyou.claims.messaging.gateway.PartnerUnavailableException;
import com.protectyou.claims.messaging.gateway.RepairerGateway;
import com.protectyou.claims.messaging.repository.RepairerMessageRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxDispatcherTest {

    @Test
    void failureToSaveOneResultDoesNotStopTheRest() {
        var messages = mock(RepairerMessageRepository.class);
        var transaction = mock(TransactionTemplate.class);
        var first = mock(RepairerMessage.class, RETURNS_DEEP_STUBS);
        var second = mock(RepairerMessage.class, RETURNS_DEEP_STUBS);
        when(messages.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(any(), any()))
                .thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("database unavailable")).doNothing()
                .when(transaction).executeWithoutResult(any());
        var dispatcher = new OutboxDispatcher(messages, mock(RepairerGateway.class), mock(ClaimActivityService.class),
                transaction, Clock.systemUTC(), 3, 0);

        dispatcher.dispatch();

        verify(second).delivered(any());
    }

    @Test
    void unavailablePartnerDoesNotUseUpAnAttempt() {
        var messages = mock(RepairerMessageRepository.class);
        var gateway = mock(RepairerGateway.class);
        var message = mock(RepairerMessage.class, RETURNS_DEEP_STUBS);
        when(messages.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(any(), any()))
                .thenReturn(List.of(message));
        doThrow(new PartnerUnavailableException("open", Duration.ofSeconds(30)))
                .when(gateway).send(anyLong(), any(), any());
        var dispatcher = new OutboxDispatcher(messages, gateway, mock(ClaimActivityService.class),
                mock(TransactionTemplate.class), Clock.systemUTC(), 3, 0);

        dispatcher.dispatch();

        verify(message).defer(any());
        verify(message, never()).deliveryFailed(any(), anyInt(), any());
    }
}
