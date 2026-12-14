package com.payguard.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payguard.persistence.repository.PaymentEventRepository;
import com.payguard.security.HmacWebhookVerifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.containers.localstack.LocalStackContainer.Service;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class PayGuardSqsIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("payguard")
            .withUsername("payguard")
            .withPassword("payguard");

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(
            DockerImageName.parse("localstack/localstack:3.8"))
            .withServices(Service.SQS);

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("payguard.sqs.enabled", () -> "true");
        registry.add("payguard.sqs.endpoint", () -> localstack.getEndpointOverride(Service.SQS).toString());
        registry.add("payguard.sqs.region", localstack::getRegion);
        registry.add("payguard.security.jwt-secret", () -> "testcontainers-jwt-secret-key-minimum-32-chars");
        registry.add("payguard.security.webhook-secrets.upi", () -> "testcontainers-upi-secret");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PaymentEventRepository eventRepository;

    @Autowired
    private SqsClient sqsClient;

    @Test
    void webhookPersistsToPostgresAndPublishesToLocalStackSqs() throws Exception {
        UUID eventId = UUID.randomUUID();
        String payload = """
                {
                  "event_id": "%s",
                  "merchant_id": "M-1042",
                  "event_type": "ALERT",
                  "status": "FAILED",
                  "amount": 500.00,
                  "error_code": "PROVIDER_OUTAGE",
                  "timestamp": "2026-12-10T10:15:30Z"
                }
                """.formatted(eventId);
        long ts = Instant.now().getEpochSecond();
        String sig = HmacWebhookVerifier.sign("testcontainers-upi-secret", ts, payload);

        mockMvc.perform(post("/v1/webhooks/upi")
                        .header("X-Signature", sig)
                        .header("X-Timestamp", String.valueOf(ts))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId.toString()));

        assertThat(eventRepository.existsByEventId(eventId)).isTrue();

        String alertQueueUrl = sqsClient.getQueueUrl(GetQueueUrlRequest.builder().queueName("alerts").build()).queueUrl();
        var messages = sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                .queueUrl(alertQueueUrl)
                .waitTimeSeconds(3)
                .build()).messages();

        assertThat(messages).isNotEmpty();
        assertThat(messages.getFirst().body()).contains(eventId.toString());
    }
}
