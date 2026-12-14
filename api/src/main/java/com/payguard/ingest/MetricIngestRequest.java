package com.payguard.ingest;

import com.payguard.common.model.EventStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MetricIngestRequest(
        @NotEmpty List<@Valid MetricEntry> metrics
) {
    public record MetricEntry(
            UUID eventId,
            @NotBlank String merchantId,
            EventStatus status,
            @PositiveOrZero BigDecimal amount,
            String currency,
            @PositiveOrZero Integer latencyMs,
            String errorCode,
            Instant timestamp
    ) {
    }
}
