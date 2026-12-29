package com.protectyou.claims.messaging.controller;

import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.protectyou.claims.messaging.dto.MessageResponse;
import com.protectyou.claims.messaging.dto.MessageRequest;
import com.protectyou.claims.messaging.dto.RepairerResponse;
import com.protectyou.claims.messaging.service.MessageService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MessageController {

    private final MessageService service;

    MessageController(MessageService service) {
        this.service = service;
    }

    @GetMapping("/repairers")
    List<RepairerResponse> repairers(@RequestParam(required = false) String market) {
        return service.repairers(market);
    }

    @GetMapping("/claims/{claimId}/messages")
    List<MessageResponse> list(@PathVariable Long claimId, @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.list(claimId, user.adjusterId());
    }

    @PostMapping("/claims/{claimId}/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    MessageResponse send(@PathVariable Long claimId, @Valid @RequestBody MessageRequest body,
            @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.queue(claimId, body.repairerId(), body.body(), body.requestId(), user.adjusterId());
    }

    @PostMapping("/messages/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    MessageResponse retry(@PathVariable Long id, @AuthenticationPrincipal AdjusterPrincipal user) {
        return service.retry(id, user.adjusterId());
    }
}
