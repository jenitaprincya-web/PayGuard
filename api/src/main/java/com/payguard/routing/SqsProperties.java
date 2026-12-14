package com.payguard.routing;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payguard.sqs")
public class SqsProperties {

    private boolean enabled = true;
    private String endpoint = "";
    private String region = "ap-south-1";
    private String eventQueueName = "payment-events";
    private String alertQueueName = "alerts";
    private boolean autoCreateQueues = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getEventQueueName() {
        return eventQueueName;
    }

    public void setEventQueueName(String eventQueueName) {
        this.eventQueueName = eventQueueName;
    }

    public String getAlertQueueName() {
        return alertQueueName;
    }

    public void setAlertQueueName(String alertQueueName) {
        this.alertQueueName = alertQueueName;
    }

    public boolean isAutoCreateQueues() {
        return autoCreateQueues;
    }

    public void setAutoCreateQueues(boolean autoCreateQueues) {
        this.autoCreateQueues = autoCreateQueues;
    }
}
