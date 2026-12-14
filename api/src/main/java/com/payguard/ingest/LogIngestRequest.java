package com.payguard.ingest;

import com.payguard.common.model.EventStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LogIngestRequest(
        @NotEmpty List<@Valid LogEntry> logs
) {
    public record LogEntry(
            UUID eventId,
            @NotBlank String merchantId,
            EventStatus status,
            String errorCode,
            String message,
            Instant timestamp
    ) {
    }
}
