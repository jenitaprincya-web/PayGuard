package com.payguard.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.audit.AuditService;
import com.payguard.persistence.entity.UserEntity;
import com.payguard.persistence.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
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
class SecurityAndAuditTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuditService auditService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void hmacVerifierRejectsTamperedBodyAndExpiredTimestamp() {
        var props = new PayGuardSecurityProperties();
        props.setWebhookSecrets(Map.of("upi", "secret-123"));
        Instant fixedNow = Instant.parse("2026-12-10T10:00:00Z");
        var verifier = new HmacWebhookVerifier(props, Clock.fixed(fixedNow, ZoneOffset.UTC));

        long ts = fixedNow.getEpochSecond();
        String body = "{\"amount\":100}";
        String sig = HmacWebhookVerifier.sign("secret-123", ts, body);

        assertThat(verifier.verify("upi", body, sig, String.valueOf(ts))).isTrue();
        assertThat(verifier.verify("upi", "{\"amount\":99999}", sig, String.valueOf(ts))).isFalse();

        long expiredTs = ts - 301;
        String expiredSig = HmacWebhookVerifier.sign("secret-123", expiredTs, body);
        assertThat(verifier.verify("upi", body, expiredSig, String.valueOf(expiredTs))).isFalse();
    }

    @Test
    void tamperedWebhookReturns401() throws Exception {
        String body = "{\"merchant_id\":\"M-1042\",\"status\":\"SUCCESS\",\"amount\":500}";
        long ts = Instant.now().getEpochSecond();
        String sig = HmacWebhookVerifier.sign("test-upi-webhook-secret", ts, body);

        mockMvc.perform(post("/v1/webhooks/upi")
                        .header("X-Signature", sig)
                        .header("X-Timestamp", String.valueOf(ts))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"merchant_id\":\"M-1042\",\"status\":\"SUCCESS\",\"amount\":99999}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingApiKeyReturns401() throws Exception {
        mockMvc.perform(post("/v1/ingest/logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"logs\":[]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void supportAgentGets403OnAdminAuditWhilePlatformAdminGets200() throws Exception {
        String agentPass = "AgentTestPass#1";
        String adminPass = "AdminTestPass#1";
        String agentEmail = "support-" + System.nanoTime() + "@payguard.dev";
        String adminEmail = "admin-" + System.nanoTime() + "@payguard.dev";

        userRepository.save(new UserEntity(null, agentEmail, passwordEncoder.encode(agentPass), Role.SUPPORT_AGENT, null));
        userRepository.save(new UserEntity(null, adminEmail, passwordEncoder.encode(adminPass), Role.PLATFORM_ADMIN, null));
        auditService.record("TEST_EVENT", "SYSTEM", "1", "Audit trail test");

        String agentToken = loginAndGetToken(agentEmail, agentPass);
        String adminToken = loginAndGetToken(adminEmail, adminPass);

        mockMvc.perform(get("/v1/admin/audit")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/v1/admin/audit")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("TEST_EVENT"));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }
}
