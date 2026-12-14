package com.payguard.observability;

import com.payguard.common.model.PaymentEvent;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/**
 * Emits domain Micrometer counters and timers exported to /actuator/prometheus.
 */
@Component
public class PayGuardMetrics {

    private final MeterRegistry meterRegistry;

    public PayGuardMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordEventIngested(PaymentEvent event) {
        meterRegistry.counter(
                "payguard.events.ingested",
                "provider", event.provider(),
                "type", event.type().name(),
                "status", event.status().name()
        ).increment();
    }

    public void recordWebhookRejected(String provider) {
        meterRegistry.counter(
                "payguard.webhooks.rejected",
                "provider", provider == null ? "unknown" : provider
        ).increment();
    }

    public void recordFraudEvaluation(boolean flagged, long durationMs) {
        meterRegistry.timer("payguard.fraud.latency").record(durationMs, TimeUnit.MILLISECONDS);
        if (flagged) {
            meterRegistry.counter("payguard.fraud.flagged").increment();
        }
    }
}
