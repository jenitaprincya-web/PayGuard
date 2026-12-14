package com.payguard.fraud;

import com.payguard.persistence.entity.PaymentEventEntity;
import java.util.List;
import java.util.Optional;

public interface FraudScorer {

    Optional<ScoreDecision> evaluateAndFlagIfRisky(PaymentEventEntity eventEntity);

    record ScoreDecision(double score, List<String> reasons, String explanation, boolean flagged) {
    }
}
