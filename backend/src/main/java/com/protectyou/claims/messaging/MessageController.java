package com.protectyou.claims.messaging;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MessageController {

    record NewMessage(
            @NotNull Long repairerId,
            @NotBlank @Size(max = 2000) String body,
            @NotBlank @Size(max = 64) String requestId) {
    }

    private final MessageService service;

    MessageController(MessageService service) {
        this.service = service;
    }

    @GetMapping("/repairers")
    List<MessageService.RepairerView> repairers(@RequestParam(required = false) String market) {
        return service.repairers(market);
    }

    @GetMapping("/claims/{claimId}/messages")
    List<MessageService.MessageView> list(@PathVariable Long claimId) {
        return service.list(claimId);
    }

    @PostMapping("/claims/{claimId}/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    MessageService.MessageView send(@PathVariable Long claimId, @Valid @RequestBody NewMessage body,
            @RequestHeader("X-Adjuster-Id") Long actorId) {
        return service.queue(claimId, body.repairerId(), body.body(), body.requestId(), actorId);
    }

    @PostMapping("/messages/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    MessageService.MessageView retry(@PathVariable Long id, @RequestHeader("X-Adjuster-Id") Long actorId) {
        return service.retry(id, actorId);
    }
}
