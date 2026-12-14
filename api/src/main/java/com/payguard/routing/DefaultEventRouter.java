package com.payguard.routing;

import com.payguard.common.exception.BadRequestException;
import com.payguard.common.model.PaymentEvent;
import com.payguard.fraud.FraudScorer;
import com.payguard.observability.PayGuardMetrics;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.repository.MerchantRepository;
import com.payguard.persistence.repository.PaymentEventRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists events idempotently by eventId, triggers synchronous fraud scoring for high-value
 * transactions, and publishes events to SQS queues.
 */
@Service
public class DefaultEventRouter implements EventRouter {

    private final PaymentEventRepository eventRepository;
    private final MerchantRepository merchantRepository;
    private final EventPublisher eventPublisher;
    private final FraudScorer fraudScorer;
    private final PayGuardMetrics metrics;
    private final BigDecimal highValueThreshold;

    @Autowired
    public DefaultEventRouter(
            PaymentEventRepository eventRepository,
            MerchantRepository merchantRepository,
            EventPublisher eventPublisher,
            @Autowired(required = false) FraudScorer fraudScorer,
            @Autowired(required = false) PayGuardMetrics metrics,
            @Value("${payguard.routing.high-value-threshold:10000.00}") BigDecimal highValueThreshold
    ) {
        this.eventRepository = eventRepository;
        this.merchantRepository = merchantRepository;
        this.eventPublisher = eventPublisher;
        this.fraudScorer = fraudScorer;
        this.metrics = metrics;
        this.highValueThreshold = highValueThreshold;
    }

    DefaultEventRouter(
            PaymentEventRepository eventRepository,
            MerchantRepository merchantRepository,
            EventPublisher eventPublisher,
            FraudScorer fraudScorer,
            BigDecimal highValueThreshold
    ) {
        this(eventRepository, merchantRepository, eventPublisher, fraudScorer, null, highValueThreshold);
    }

    @Override
    @Transactional
    public RoutingResult route(PaymentEvent event, String rawPayload) {
        if (eventRepository.existsByEventId(event.eventId())) {
            return new RoutingResult(event.eventId(), true, false, null, "duplicate");
        }
        if (!merchantRepository.existsById(event.merchantId())) {
            throw new BadRequestException("Unknown merchantId: " + event.merchantId());
        }

        PaymentEventEntity saved = eventRepository.save(PaymentEventEntity.from(event, rawPayload));

        boolean flagged = false;
        Double fraudScore = null;
        if (fraudScorer != null && event.isHighValue(highValueThreshold)) {
            Optional<FraudScorer.ScoreDecision> decision = fraudScorer.evaluateAndFlagIfRisky(saved);
            if (decision.isPresent()) {
                flagged = decision.get().flagged();
                fraudScore = decision.get().score();
            }
        }

        String targetQueue = eventPublisher.publish(event);
        if (metrics != null) {
            metrics.recordEventIngested(event);
        }
        return new RoutingResult(event.eventId(), false, flagged, fraudScore, targetQueue);
    }
}
