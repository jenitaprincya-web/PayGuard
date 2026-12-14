package com.payguard.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import com.payguard.fraud.FraudScorer;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.repository.MerchantRepository;
import com.payguard.persistence.repository.PaymentEventRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DefaultEventRouterTest {

    @Mock
    private PaymentEventRepository eventRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private FraudScorer fraudScorer;

    private DefaultEventRouter router;

    @BeforeEach
    void setUp() {
        router = new DefaultEventRouter(
                eventRepository,
                merchantRepository,
                eventPublisher,
                fraudScorer,
                new BigDecimal("10000.00")
        );
    }

    @Test
    void skipsDuplicateEventsWithoutPublishing() {
        var event = sampleEvent(EventType.TXN, new BigDecimal("500.00"));
        when(eventRepository.existsByEventId(event.eventId())).thenReturn(true);

        var result = router.route(event, "{}");

        assertThat(result.duplicate()).isTrue();
        verify(eventRepository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void invokesFraudScorerForHighValueTransactions() {
        var event = sampleEvent(EventType.TXN, new BigDecimal("95000.00"));
        when(eventRepository.existsByEventId(event.eventId())).thenReturn(false);
        when(merchantRepository.existsById("M-1042")).thenReturn(true);
        when(eventRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(fraudScorer.evaluateAndFlagIfRisky(any(PaymentEventEntity.class)))
                .thenReturn(Optional.of(new FraudScorer.ScoreDecision(0.92, List.of("high_amount"), "High risk", true)));
        when(eventPublisher.publish(event)).thenReturn("payment-events");

        var result = router.route(event, "{}");

        assertThat(result.duplicate()).isFalse();
        assertThat(result.flagged()).isTrue();
        assertThat(result.fraudScore()).isEqualTo(0.92);
        assertThat(result.targetQueue()).isEqualTo("payment-events");
    }

    @Test
    void skipsFraudScorerForLowValueEvents() {
        var event = sampleEvent(EventType.ALERT, new BigDecimal("500.00"));
        when(eventRepository.existsByEventId(event.eventId())).thenReturn(false);
        when(merchantRepository.existsById("M-1042")).thenReturn(true);
        when(eventRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eventPublisher.publish(event)).thenReturn("alerts");

        var result = router.route(event, "{}");

        assertThat(result.flagged()).isFalse();
        assertThat(result.targetQueue()).isEqualTo("alerts");
        verify(fraudScorer, never()).evaluateAndFlagIfRisky(any());
    }

    private PaymentEvent sampleEvent(EventType type, BigDecimal amount) {
        return new PaymentEvent(
                UUID.randomUUID(), "UPI_X", "M-1042",
                type, EventStatus.SUCCESS, amount, "INR",
                180, null, Instant.now()
        );
    }
}
