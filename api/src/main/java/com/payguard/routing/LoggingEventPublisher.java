package com.payguard.routing;

import com.payguard.common.model.PaymentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Fallback publisher used when payguard.sqs.enabled=false (e.g. local H2 test profile).
 */
@Component
@ConditionalOnProperty(name = "payguard.sqs.enabled", havingValue = "false")
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public String publish(PaymentEvent event) {
        String target = event.isAlert() ? "alerts" : "payment-events";
        log.debug("SQS disabled; skipping publish of eventId={} to {}", event.eventId(), target);
        return target;
    }
}
