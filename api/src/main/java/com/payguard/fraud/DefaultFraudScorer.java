package com.payguard.fraud;

import com.payguard.observability.PayGuardMetrics;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.repository.FraudFlagRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DefaultFraudScorer implements FraudScorer {

    private final FraudScoreClient client;
    private final FraudFlagRepository fraudFlagRepository;
    private final FraudClientProperties properties;
    private final PayGuardMetrics metrics;

    @Autowired
    public DefaultFraudScorer(
            FraudScoreClient client,
            FraudFlagRepository fraudFlagRepository,
            FraudClientProperties properties,
            @Autowired(required = false) PayGuardMetrics metrics
    ) {
        this.client = client;
        this.fraudFlagRepository = fraudFlagRepository;
        this.properties = properties;
        this.metrics = metrics;
    }

    DefaultFraudScorer(
            FraudScoreClient client,
            FraudFlagRepository fraudFlagRepository,
            FraudClientProperties properties
    ) {
        this(client, fraudFlagRepository, properties, null);
    }

    @Override
    public Optional<ScoreDecision> evaluateAndFlagIfRisky(PaymentEventEntity eventEntity) {
        long startNs = System.nanoTime();
        Optional<FraudScoreResponse> responseOpt = client.score(eventEntity.toCanonical());
        if (responseOpt.isEmpty()) {
            return Optional.empty();
        }

        FraudScoreResponse response = responseOpt.get();
        List<String> reasons = response.reasons() == null ? List.of() : response.reasons();
        boolean risky = response.score() >= properties.getFlagThreshold();

        if (risky && fraudFlagRepository.findByEventEventId(eventEntity.getEventId()).isEmpty()) {
            fraudFlagRepository.save(new FraudFlagEntity(
                    null,
                    eventEntity,
                    response.score(),
                    String.join(",", reasons),
                    response.explanation()
            ));
        }
        if (metrics != null) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            metrics.recordFraudEvaluation(risky, elapsedMs);
        }

        return Optional.of(new ScoreDecision(response.score(), reasons, response.explanation(), risky));
    }
}
