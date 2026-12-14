package com.payguard.fraud;

import com.payguard.common.model.PaymentEvent;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls the Python FastAPI fraud-scoring service with Resilience4j retry and circuit breaker.
 */
@Component
public class FraudScoreClient {

    private static final Logger log = LoggerFactory.getLogger(FraudScoreClient.class);

    private final RestClient restClient;
    private final FraudClientProperties properties;

    public FraudScoreClient(
            @Qualifier("fraudRestClient") RestClient restClient,
            FraudClientProperties properties
    ) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Retry(name = "fraudService")
    @CircuitBreaker(name = "fraudService", fallbackMethod = "fallbackScore")
    public Optional<FraudScoreResponse> score(PaymentEvent event) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }
        FraudScoreResponse response = restClient.post()
                .uri("/score")
                .contentType(MediaType.APPLICATION_JSON)
                .body(event)
                .retrieve()
                .body(FraudScoreResponse.class);
        return Optional.ofNullable(response);
    }

    @SuppressWarnings("unused")
    private Optional<FraudScoreResponse> fallbackScore(PaymentEvent event, Throwable ex) {
        log.warn("Fraud scoring unavailable for eventId={}; continuing ingestion without score. Cause: {}",
                event.eventId(), ex.getMessage());
        return Optional.empty();
    }
}
