package com.payguard.normalize;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Normalizes UPI_X provider webhooks (snake_case fields) into canonical PaymentEvents.
 */
@Component
public class UpiXNormalizer implements EventNormalizer {

    private final ObjectMapper objectMapper;

    public UpiXNormalizer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String providerKey() {
        return "upi";
    }

    @Override
    public PaymentEvent normalize(String rawJson) {
        JsonNode root = JsonPayloadHelper.parseObject(objectMapper, rawJson);
        UUID eventId = JsonPayloadHelper.parseUuidOrGenerate(root, "event_id", "txn_id", "eventId");
        String merchantId = JsonPayloadHelper.requireText(root, "merchant_id", "merchantId");
        EventType type = JsonPayloadHelper.parseEventType(
                JsonPayloadHelper.optionalText(root, "event_type", "type"), EventType.TXN);
        var status = JsonPayloadHelper.parseStatus(JsonPayloadHelper.optionalText(root, "status"));
        BigDecimal amount = JsonPayloadHelper.parseDecimal(root, "amount");
        String currency = JsonPayloadHelper.optionalText(root, "currency");
        Integer latencyMs = JsonPayloadHelper.optionalInt(root, "latency_ms", "latencyMs");
        String errorCode = JsonPayloadHelper.optionalText(root, "error_code", "errorCode");
        var timestamp = JsonPayloadHelper.parseInstantOrNow(root, "timestamp", "created_at");

        return new PaymentEvent(
                eventId,
                "UPI_X",
                merchantId,
                type,
                status,
                amount,
                currency == null ? "INR" : currency,
                latencyMs,
                errorCode,
                timestamp
        );
    }
}
