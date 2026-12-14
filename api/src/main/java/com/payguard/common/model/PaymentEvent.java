package com.payguard.common.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Canonical payment event shared across ingestion, routing, storage, and fraud scoring.
 */
public record PaymentEvent(
        @NotNull UUID eventId,
        @NotBlank String provider,
        @NotBlank String merchantId,
        @NotNull EventType type,
        @NotNull EventStatus status,
        @NotNull @PositiveOrZero BigDecimal amount,
        @NotBlank String currency,
        @PositiveOrZero Integer latencyMs,
        String errorCode,
        @NotNull Instant timestamp
) {

    public boolean isAlert() {
        return type == EventType.ALERT;
    }

    public boolean isHighValue(BigDecimal threshold) {
        return amount != null && amount.compareTo(threshold) > 0;
    }
}
