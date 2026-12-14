package com.payguard.webhook;

import java.util.UUID;

public record WebhookAckResponse(
        UUID eventId,
        String provider,
        boolean duplicate,
        boolean flagged
) {
}
