package com.payguard.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payguard.persistence.entity.ApiKeyEntity;
import com.payguard.persistence.repository.ApiKeyRepository;
import com.payguard.persistence.repository.PaymentEventRepository;
import com.payguard.security.ApiKeyHashUtil;
import com.payguard.security.HmacWebhookVerifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebhookAndIngestIntegrationTest {

    private static final String TEST_UPI_SECRET = "test-upi-webhook-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PaymentEventRepository eventRepository;

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    private String rawApiKey;

    @BeforeEach
    void setUpApiKey() {
        rawApiKey = ApiKeyHashUtil.generateRawKey();
        apiKeyRepository.save(new ApiKeyEntity(
                null,
                "M-1042",
                ApiKeyHashUtil.prefixOf(rawApiKey),
                ApiKeyHashUtil.sha256Hex(rawApiKey),
                "test-ingest-key"
        ));
    }

    @Test
    void ingestsUpiWebhookAndHandlesDuplicateIdempotently() throws Exception {
        UUID eventId = UUID.randomUUID();
        String payload = """
                {
                  "event_id": "%s",
                  "merchant_id": "M-1042",
                  "event_type": "TXN",
                  "status": "SUCCESS",
                  "amount": 1500.00,
                  "latency_ms": 140,
                  "timestamp": "2026-12-10T10:15:30Z"
                }
                """.formatted(eventId);
        long ts = Instant.now().getEpochSecond();
        String sig = HmacWebhookVerifier.sign(TEST_UPI_SECRET, ts, payload);

        mockMvc.perform(post("/v1/webhooks/upi")
                        .header("X-Signature", sig)
                        .header("X-Timestamp", String.valueOf(ts))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.duplicate").value(false));

        mockMvc.perform(post("/v1/webhooks/upi")
                        .header("X-Signature", sig)
                        .header("X-Timestamp", String.valueOf(ts))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));

        assertThat(eventRepository.existsByEventId(eventId)).isTrue();
    }

    @Test
    void rejectsUnknownProviderEvenIfUnconfigured() throws Exception {
        mockMvc.perform(post("/v1/webhooks/unknown")
                        .header("X-Signature", "deadbeef")
                        .header("X-Timestamp", String.valueOf(Instant.now().getEpochSecond()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ingestsBatchLogsAndMetricsWithValidApiKey() throws Exception {
        String logsJson = """
                {
                  "logs": [
                    {
                      "merchantId": "M-1042",
                      "status": "FAILED",
                      "errorCode": "UPI_GATEWAY_502",
                      "message": "Upstream timeout"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/v1/ingest/logs")
                        .header("X-API-Key", rawApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(logsJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.duplicates").value(0));

        String metricsJson = """
                {
                  "metrics": [
                    {
                      "merchantId": "M-1042",
                      "status": "SUCCESS",
                      "amount": 250.00,
                      "latencyMs": 115
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/v1/ingest/metrics")
                        .header("X-API-Key", rawApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(metricsJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1));
    }
}
