package com.payguard.fraud;

import static org.assertj.core.api.Assertions.assertThat;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "payguard.fraud.enabled=true",
        "payguard.fraud.base-url=http://127.0.0.1:19999",
        "payguard.fraud.timeout-ms=300"
})
class FraudResilienceIntegrationTest {

    @Autowired
    private FraudScoreClient fraudScoreClient;

    @Test
    void circuitBreakerFallbackReturnsEmptyWhenFraudServiceIsUnreachable() {
        var event = new PaymentEvent(
                UUID.randomUUID(), "UPI_X", "M-1042",
                EventType.TXN, EventStatus.SUCCESS,
                new BigDecimal("95000.00"), "INR", 120, null, Instant.now()
        );

        var result = fraudScoreClient.score(event);

        assertThat(result).isEmpty();
    }
}
