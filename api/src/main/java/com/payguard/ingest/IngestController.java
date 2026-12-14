package com.payguard.ingest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.exception.BadRequestException;
import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import com.payguard.routing.EventRouter;
import com.payguard.routing.RoutingResult;
import com.payguard.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/ingest")
@Tag(name = "Ingest", description = "Merchant application batch log and metric ingestion")
public class IngestController {

    private static final String PROVIDER_NAME = "MERCHANT_APP";

    private final EventRouter eventRouter;
    private final ObjectMapper objectMapper;

    public IngestController(EventRouter eventRouter, ObjectMapper objectMapper) {
        this.eventRouter = eventRouter;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/logs")
    @Operation(summary = "Ingest a batch of merchant payment logs")
    public ResponseEntity<IngestBatchResponse> ingestLogs(@Valid @RequestBody LogIngestRequest request) {
        List<PaymentEvent> events = request.logs().stream()
                .map(entry -> new PaymentEvent(
                        entry.eventId() != null ? entry.eventId() : UUID.randomUUID(),
                        PROVIDER_NAME,
                        entry.merchantId(),
                        entry.status() == EventStatus.FAILED ? EventType.ALERT : EventType.LOG,
                        entry.status() != null ? entry.status() : EventStatus.SUCCESS,
                        BigDecimal.ZERO,
                        "INR",
                        null,
                        entry.errorCode(),
                        entry.timestamp() != null ? entry.timestamp() : Instant.now()
                ))
                .toList();
        return ResponseEntity.ok(routeBatch(events, request.logs()));
    }

    @PostMapping("/metrics")
    @Operation(summary = "Ingest a batch of merchant latency/payment metrics")
    public ResponseEntity<IngestBatchResponse> ingestMetrics(@Valid @RequestBody MetricIngestRequest request) {
        List<PaymentEvent> events = request.metrics().stream()
                .map(entry -> new PaymentEvent(
                        entry.eventId() != null ? entry.eventId() : UUID.randomUUID(),
                        PROVIDER_NAME,
                        entry.merchantId(),
                        EventType.METRIC,
                        entry.status() != null ? entry.status() : EventStatus.SUCCESS,
                        entry.amount() != null ? entry.amount() : BigDecimal.ZERO,
                        entry.currency() != null ? entry.currency() : "INR",
                        entry.latencyMs(),
                        entry.errorCode(),
                        entry.timestamp() != null ? entry.timestamp() : Instant.now()
                ))
                .toList();
        return ResponseEntity.ok(routeBatch(events, request.metrics()));
    }

    private IngestBatchResponse routeBatch(List<PaymentEvent> events, List<?> rawItems) {
        String apiKeyMerchant = SecurityUtils.currentApiKey()
                .map(k -> k.merchantId())
                .orElse(null);

        int accepted = 0;
        int duplicates = 0;
        for (int i = 0; i < events.size(); i++) {
            PaymentEvent event = events.get(i);
            if (apiKeyMerchant != null && !apiKeyMerchant.equals(event.merchantId())) {
                throw new BadRequestException("API key is not authorized for merchantId: " + event.merchantId());
            }
            RoutingResult result = eventRouter.route(event, serializeQuietly(rawItems.get(i)));
            if (result.duplicate()) {
                duplicates++;
            } else {
                accepted++;
            }
        }
        return new IngestBatchResponse(accepted, duplicates);
    }

    private String serializeQuietly(Object item) {
        try {
            return objectMapper.writeValueAsString(item);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
