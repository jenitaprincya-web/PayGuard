package com.payguard.common.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentEventTest {

    @Test
    void detectsAlertsAndHighValueTransactions() {
        var event = new PaymentEvent(
                UUID.randomUUID(),
                "UPI_X",
                "M-1042",
                EventType.ALERT,
                EventStatus.FAILED,
                new BigDecimal("12500.00"),
                "INR",
                840,
                "BANK_TIMEOUT",
                Instant.parse("2026-12-10T10:15:30Z")
        );

        assertThat(event.isAlert()).isTrue();
        assertThat(event.isHighValue(new BigDecimal("10000.00"))).isTrue();
        assertThat(event.isHighValue(new BigDecimal("15000.00"))).isFalse();
    }
}
