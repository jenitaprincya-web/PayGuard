package com.payguard.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payguard.security.HmacWebhookVerifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
@ActiveProfiles("test")
class ObservabilityAndRateLimitTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesCustomPrometheusMetricsAfterIngestion() throws Exception {
        String payload = """
                {
                  "event_id": "%s",
                  "merchant_id": "M-1042",
                  "event_type": "TXN",
                  "status": "SUCCESS",
                  "amount": 500.00,
                  "timestamp": "2026-12-10T10:15:30Z"
                }
                """.formatted(UUID.randomUUID());
        long ts = Instant.now().getEpochSecond();
        String sig = HmacWebhookVerifier.sign("test-upi-webhook-secret", ts, payload);

        mockMvc.perform(post("/v1/webhooks/upi")
                        .header("X-Signature", sig)
                        .header("X-Timestamp", String.valueOf(ts))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        String metricsBody = mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(metricsBody).contains("payguard_events_ingested_total");
    }

    @Test
    void rateLimiterReturns429WhenBucketExhausted() throws Exception {
        var filter = new RateLimitFilter(true, 2);

        for (int i = 0; i < 2; i++) {
            var req = new MockHttpServletRequest("GET", "/v1/alerts");
            req.setRemoteAddr("10.0.0.9");
            var res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        var blockedReq = new MockHttpServletRequest("GET", "/v1/alerts");
        blockedReq.setRemoteAddr("10.0.0.9");
        var blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertThat(blockedRes.getStatus()).isEqualTo(429);
    }
}
