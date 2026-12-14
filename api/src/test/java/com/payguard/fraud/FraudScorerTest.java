package com.payguard.fraud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.repository.FraudFlagRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class FraudScorerTest {

    private MockRestServiceServer mockServer;
    private FraudFlagRepository fraudFlagRepository;
    private DefaultFraudScorer scorer;

    @BeforeEach
    void setUp() {
        var props = new FraudClientProperties();
        props.setEnabled(true);
        props.setBaseUrl("http://fraud-service.local");
        props.setFlagThreshold(0.8);

        RestClient.Builder builder = RestClient.builder().baseUrl(props.getBaseUrl());
        mockServer = MockRestServiceServer.bindTo(builder).build();
        var client = new FraudScoreClient(builder.build(), props);

        fraudFlagRepository = mock(FraudFlagRepository.class);
        scorer = new DefaultFraudScorer(client, fraudFlagRepository, props);
    }

    @Test
    void flagsHighRiskScoreAndPersistsExplanation() {
        var entity = sampleEntity(new BigDecimal("95000.00"));
        when(fraudFlagRepository.findByEventEventId(entity.getEventId())).thenReturn(Optional.empty());

        mockServer.expect(requestTo("http://fraud-service.local/score"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"score\":0.92,\"reasons\":[\"amount_above_50k_threshold\",\"late_night_activity\"],"
                                + "\"explanation\":\"Flagged late-night high-value UPI transfer.\"}",
                        MediaType.APPLICATION_JSON
                ));

        var decision = scorer.evaluateAndFlagIfRisky(entity);

        assertThat(decision).isPresent();
        assertThat(decision.get().flagged()).isTrue();
        assertThat(decision.get().score()).isEqualTo(0.92);
        verify(fraudFlagRepository).save(any(FraudFlagEntity.class));
        mockServer.verify();
    }

    @Test
    void doesNotFlagWhenScoreBelowThreshold() {
        var entity = sampleEntity(new BigDecimal("12000.00"));

        mockServer.expect(requestTo("http://fraud-service.local/score"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"score\":0.31,\"reasons\":[\"amount_above_10k_threshold\"],\"explanation\":null}",
                        MediaType.APPLICATION_JSON
                ));

        var decision = scorer.evaluateAndFlagIfRisky(entity);

        assertThat(decision).isPresent();
        assertThat(decision.get().flagged()).isFalse();
        verify(fraudFlagRepository, never()).save(any());
        mockServer.verify();
    }

    private PaymentEventEntity sampleEntity(BigDecimal amount) {
        return PaymentEventEntity.from(
                new PaymentEvent(
                        UUID.randomUUID(), "UPI_X", "M-1042",
                        EventType.TXN, EventStatus.SUCCESS, amount, "INR",
                        240, null, Instant.parse("2026-12-10T20:00:00Z")
                ),
                "{}"
        );
    }
}
