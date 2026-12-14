package com.payguard.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.entity.UserEntity;
import com.payguard.persistence.repository.FraudFlagRepository;
import com.payguard.persistence.repository.PaymentEventRepository;
import com.payguard.persistence.repository.UserRepository;
import com.payguard.security.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardAndReviewIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PaymentEventRepository eventRepository;

    @Autowired
    private FraudFlagRepository fraudFlagRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private String merchantToken;
    private String supportToken;
    private FraudFlagEntity seededFlag;

    @BeforeEach
    void setUp() throws Exception {
        String pass = "DashPass#123";
        String mEmail = "merchant-" + System.nanoTime() + "@payguard.dev";
        String sEmail = "support-" + System.nanoTime() + "@payguard.dev";

        userRepository.save(new UserEntity(null, mEmail, passwordEncoder.encode(pass), Role.MERCHANT_ADMIN, "M-1042"));
        userRepository.save(new UserEntity(null, sEmail, passwordEncoder.encode(pass), Role.SUPPORT_AGENT, null));

        merchantToken = login(mEmail, pass);
        supportToken = login(sEmail, pass);

        var failedTxn = eventRepository.save(PaymentEventEntity.from(
                new PaymentEvent(
                        UUID.randomUUID(), "UPI_X", "M-1042",
                        EventType.TXN, EventStatus.FAILED,
                        new BigDecimal("4200.00"), "INR", 900, "BANK_TIMEOUT",
                        Instant.parse("2026-12-10T10:00:00Z")
                ), "{}"
        ));
        var alertEvt = eventRepository.save(PaymentEventEntity.from(
                new PaymentEvent(
                        UUID.randomUUID(), "CARD_GW", "M-1042",
                        EventType.ALERT, EventStatus.FAILED,
                        BigDecimal.ZERO, "INR", 3500, "GATEWAY_503",
                        Instant.parse("2026-12-10T10:05:00Z")
                ), "{}"
        ));
        var riskyTxn = eventRepository.save(PaymentEventEntity.from(
                new PaymentEvent(
                        UUID.randomUUID(), "UPI_X", "M-2001",
                        EventType.TXN, EventStatus.SUCCESS,
                        new BigDecimal("95000.00"), "INR", 1200, null,
                        Instant.parse("2026-12-10T20:00:00Z")
                ), "{}"
        ));
        seededFlag = fraudFlagRepository.save(new FraudFlagEntity(
                null, riskyTxn, 0.92, "amount_above_50k_threshold,late_night_activity", "High-value late-night UPI transfer."
        ));
        assertThat(failedTxn.getEventId()).isNotNull();
        assertThat(alertEvt.getEventId()).isNotNull();
    }

    @Test
    void merchantAdminViewsOwnTransactionsAndCreatesApiKey() throws Exception {
        mockMvc.perform(get("/v1/transactions?status=FAILED&merchantId=M-2001")
                        .header("Authorization", "Bearer " + merchantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].merchantId").value("M-1042"));

        mockMvc.perform(post("/v1/merchants/M-1042/api-keys")
                        .header("Authorization", "Bearer " + merchantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"checkout-prod\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rawApiKey").isNotEmpty());

        // Cannot manage another merchant's API keys
        mockMvc.perform(post("/v1/merchants/M-2001/api-keys")
                        .header("Authorization", "Bearer " + merchantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"hack\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportAgentViewsAlertsAndReviewsFlaggedTransaction() throws Exception {
        mockMvc.perform(get("/v1/alerts?open=true")
                        .header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("ALERT"));

        mockMvc.perform(get("/v1/flagged?status=OPEN")
                        .header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].score").value(0.92));

        mockMvc.perform(patch("/v1/flagged/" + seededFlag.getId() + "/review")
                        .header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewStatus\":\"CONFIRMED_FRAUD\",\"note\":\"Customer confirmed unauthorized.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("CONFIRMED_FRAUD"))
                .andExpect(jsonPath("$.notes[0].note").value("Customer confirmed unauthorized."));

        // Support agent cannot access merchant transaction listing
        mockMvc.perform(get("/v1/transactions")
                        .header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isForbidden());
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
