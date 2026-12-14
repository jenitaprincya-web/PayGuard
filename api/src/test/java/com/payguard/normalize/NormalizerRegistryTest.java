package com.payguard.normalize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.exception.UnsupportedProviderException;
import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NormalizerRegistryTest {

    private NormalizerRegistry registry;

    @BeforeEach
    void setUp() {
        var mapper = new ObjectMapper();
        registry = new NormalizerRegistry(List.of(
                new UpiXNormalizer(mapper),
                new CardGatewayNormalizer(mapper)
        ));
    }

    @Test
    void normalizesUpiWebhookPayload() {
        String json = """
                {
                  "txn_id": "11111111-1111-1111-1111-111111111111",
                  "merchant_id": "M-1042",
                  "event_type": "TXN",
                  "status": "FAILED",
                  "amount": 12500.00,
                  "currency": "INR",
                  "latency_ms": 840,
                  "error_code": "BANK_TIMEOUT",
                  "timestamp": "2026-12-10T10:15:30Z"
                }
                """;

        var event = registry.normalize("upi", json);

        assertThat(event.provider()).isEqualTo("UPI_X");
        assertThat(event.merchantId()).isEqualTo("M-1042");
        assertThat(event.type()).isEqualTo(EventType.TXN);
        assertThat(event.status()).isEqualTo(EventStatus.FAILED);
        assertThat(event.amount()).isEqualByComparingTo(new BigDecimal("12500.00"));
        assertThat(event.errorCode()).isEqualTo("BANK_TIMEOUT");
    }

    @Test
    void normalizesCardGatewayPaisePayload() {
        String json = """
                {
                  "charge_id": "22222222-2222-2222-2222-222222222222",
                  "merchant": "M-2001",
                  "kind": "PAYMENT",
                  "state": "CAPTURED",
                  "amountPaise": 49950,
                  "latencyMs": 190,
                  "occurredAt": "2026-12-10T11:00:00Z"
                }
                """;

        var event = registry.normalize("card", json);

        assertThat(event.provider()).isEqualTo("CARD_GW");
        assertThat(event.merchantId()).isEqualTo("M-2001");
        assertThat(event.status()).isEqualTo(EventStatus.SUCCESS);
        assertThat(event.amount()).isEqualByComparingTo(new BigDecimal("499.50"));
    }

    @Test
    void rejectsUnsupportedProvider() {
        assertThatThrownBy(() -> registry.normalize("crypto", "{}"))
                .isInstanceOf(UnsupportedProviderException.class);
    }
}
