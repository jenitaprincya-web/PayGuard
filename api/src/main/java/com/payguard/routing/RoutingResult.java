package com.payguard.routing;

import java.util.UUID;

public record RoutingResult(
        UUID eventId,
        boolean duplicate,
        boolean flagged,
        Double fraudScore,
        String targetQueue
) {
}
