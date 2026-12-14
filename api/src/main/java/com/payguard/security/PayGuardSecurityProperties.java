package com.payguard.security;

import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payguard.security")
public class PayGuardSecurityProperties {

    private String jwtSecret = "";
    private long jwtTtlSeconds = 3600;
    private Map<String, String> webhookSecrets = new HashMap<>();

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public long getJwtTtlSeconds() {
        return jwtTtlSeconds;
    }

    public void setJwtTtlSeconds(long jwtTtlSeconds) {
        this.jwtTtlSeconds = jwtTtlSeconds;
    }

    public Map<String, String> getWebhookSecrets() {
        return webhookSecrets;
    }

    public void setWebhookSecrets(Map<String, String> webhookSecrets) {
        this.webhookSecrets = webhookSecrets;
    }
}
