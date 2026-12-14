package com.payguard.webhook;

import com.payguard.common.model.PaymentEvent;
import com.payguard.normalize.NormalizerRegistry;
import com.payguard.routing.EventRouter;
import com.payguard.routing.RoutingResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/webhooks")
@Tag(name = "Webhooks", description = "Provider webhook ingestion endpoints")
public class WebhookController {

    private final NormalizerRegistry normalizerRegistry;
    private final EventRouter eventRouter;

    public WebhookController(NormalizerRegistry normalizerRegistry, EventRouter eventRouter) {
        this.normalizerRegistry = normalizerRegistry;
        this.eventRouter = eventRouter;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Receive and normalize a provider payment/alert webhook")
    public ResponseEntity<WebhookAckResponse> receiveWebhook(
            @PathVariable String provider,
            @RequestBody String rawBody
    ) {
        PaymentEvent event = normalizerRegistry.normalize(provider, rawBody);
        RoutingResult result = eventRouter.route(event, rawBody);
        return ResponseEntity.ok(new WebhookAckResponse(
                result.eventId(),
                event.provider(),
                result.duplicate(),
                result.flagged()
        ));
    }
}
