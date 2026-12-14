package com.payguard.fraud;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payguard.fraud")
public class FraudClientProperties {

    private boolean enabled = true;
    private String baseUrl = "http://localhost:8000";
    private int timeoutMs = 2000;
    private double flagThreshold = 0.8;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public double getFlagThreshold() {
        return flagThreshold;
    }

    public void setFlagThreshold(double flagThreshold) {
        this.flagThreshold = flagThreshold;
    }
}
