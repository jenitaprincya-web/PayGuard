package com.payguard.normalize;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Normalizes CARD_GW provider webhooks (supports amountPaise or decimal amount) into canonical PaymentEvents.
 */
@Component
public class CardGatewayNormalizer implements EventNormalizer {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private final ObjectMapper objectMapper;

    public CardGatewayNormalizer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String providerKey() {
        return "card";
    }

    @Override
    public PaymentEvent normalize(String rawJson) {
        JsonNode root = JsonPayloadHelper.parseObject(objectMapper, rawJson);
        UUID eventId = JsonPayloadHelper.parseUuidOrGenerate(root, "eventId", "chargeId", "charge_id");
        String merchantId = JsonPayloadHelper.requireText(root, "merchantId", "merchant");
        EventType type = JsonPayloadHelper.parseEventType(
                JsonPayloadHelper.optionalText(root, "kind", "type"), EventType.TXN);
        var status = JsonPayloadHelper.parseStatus(JsonPayloadHelper.optionalText(root, "state", "status"));

        BigDecimal amount;
        if (root.hasNonNull("amountPaise")) {
            amount = JsonPayloadHelper.parseDecimal(root, "amountPaise").divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        } else {
            amount = JsonPayloadHelper.parseDecimal(root, "amount");
        }

        String currency = JsonPayloadHelper.optionalText(root, "currency");
        Integer latencyMs = JsonPayloadHelper.optionalInt(root, "latencyMs", "latency_ms");
        String errorCode = JsonPayloadHelper.optionalText(root, "declineCode", "errorCode", "error_code");
        var timestamp = JsonPayloadHelper.parseInstantOrNow(root, "occurredAt", "timestamp");

        return new PaymentEvent(
                eventId,
                "CARD_GW",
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
