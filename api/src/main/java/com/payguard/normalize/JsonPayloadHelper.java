package com.payguard.normalize;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.exception.BadRequestException;
import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

final class JsonPayloadHelper {

    private JsonPayloadHelper() {
    }

    static JsonNode parseObject(ObjectMapper mapper, String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new BadRequestException("Webhook payload cannot be empty");
        }
        try {
            JsonNode node = mapper.readTree(rawJson);
            if (!node.isObject()) {
                throw new BadRequestException("Webhook payload must be a JSON object");
            }
            return node;
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Invalid JSON payload: " + e.getMessage());
        }
    }

    static String requireText(JsonNode node, String... fieldNames) {
        String value = optionalText(node, fieldNames);
        if (value == null || value.isBlank()) {
            throw new BadRequestException("Missing required field: " + String.join(" or ", fieldNames));
        }
        return value;
    }

    static String optionalText(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            JsonNode child = node.get(name);
            if (child != null && !child.isNull() && !child.asText().isBlank()) {
                return child.asText().trim();
            }
        }
        return null;
    }

    static UUID parseUuidOrGenerate(JsonNode node, String... fieldNames) {
        String raw = optionalText(node, fieldNames);
        if (raw == null) {
            return UUID.randomUUID();
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return UUID.nameUUIDFromBytes(raw.getBytes());
        }
    }

    static BigDecimal parseDecimal(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            JsonNode child = node.get(name);
            if (child != null && !child.isNull()) {
                try {
                    BigDecimal val = child.isNumber() ? child.decimalValue() : new BigDecimal(child.asText().trim());
                    if (val.compareTo(BigDecimal.ZERO) < 0) {
                        throw new BadRequestException("Amount cannot be negative");
                    }
                    return val;
                } catch (NumberFormatException e) {
                    throw new BadRequestException("Invalid numeric value for " + name);
                }
            }
        }
        return BigDecimal.ZERO;
    }

    static Integer optionalInt(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            JsonNode child = node.get(name);
            if (child != null && !child.isNull()) {
                return child.asInt();
            }
        }
        return null;
    }

    static Instant parseInstantOrNow(JsonNode node, String... fieldNames) {
        String raw = optionalText(node, fieldNames);
        if (raw == null) {
            return Instant.now();
        }
        try {
            return Instant.parse(raw);
        } catch (Exception e) {
            throw new BadRequestException("Invalid ISO-8601 timestamp: " + raw);
        }
    }

    static EventType parseEventType(String raw, EventType defaultType) {
        if (raw == null || raw.isBlank()) {
            return defaultType;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "TXN", "TRANSACTION", "PAYMENT", "CHARGE" -> EventType.TXN;
            case "ALERT", "OUTAGE", "INCIDENT" -> EventType.ALERT;
            case "LOG" -> EventType.LOG;
            case "METRIC" -> EventType.METRIC;
            default -> throw new BadRequestException("Unknown event type: " + raw);
        };
    }

    static EventStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("Missing required field: status");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "SUCCESS", "SUCCEEDED", "CAPTURED", "OK" -> EventStatus.SUCCESS;
            case "FAILED", "FAILURE", "DECLINED", "ERROR", "TIMEOUT" -> EventStatus.FAILED;
            case "PENDING", "PROCESSING", "INITIATED" -> EventStatus.PENDING;
            default -> throw new BadRequestException("Unknown status: " + raw);
        };
    }
}
