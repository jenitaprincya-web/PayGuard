package com.payguard.persistence.entity;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_events")
public class PaymentEventEntity {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "provider", length = 64, nullable = false)
    private String provider;

    @Column(name = "merchant_id", length = 64, nullable = false)
    private String merchantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 16, nullable = false)
    private EventType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    private EventStatus status;

    @Column(name = "amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "currency", length = 8, nullable = false)
    private String currency;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "raw_payload", columnDefinition = "TEXT")
    private String rawPayload;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentEventEntity() {
    }

    public static PaymentEventEntity from(PaymentEvent event, String rawPayload) {
        var entity = new PaymentEventEntity();
        entity.eventId = event.eventId();
        entity.provider = event.provider();
        entity.merchantId = event.merchantId();
        entity.type = event.type();
        entity.status = event.status();
        entity.amount = event.amount();
        entity.currency = event.currency();
        entity.latencyMs = event.latencyMs();
        entity.errorCode = event.errorCode();
        entity.rawPayload = rawPayload;
        entity.eventTimestamp = event.timestamp();
        return entity;
    }

    public PaymentEvent toCanonical() {
        return new PaymentEvent(
                eventId,
                provider,
                merchantId,
                type,
                status,
                amount,
                currency,
                latencyMs,
                errorCode,
                eventTimestamp
        );
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getProvider() {
        return provider;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public EventType getType() {
        return type;
    }

    public EventStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Integer getLatencyMs() {
        return latencyMs;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getRawPayload() {
        return rawPayload;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
