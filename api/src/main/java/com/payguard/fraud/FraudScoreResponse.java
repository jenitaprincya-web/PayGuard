package com.payguard.fraud;

import java.util.List;

public record FraudScoreResponse(
        double score,
        List<String> reasons,
        String explanation
) {
}
