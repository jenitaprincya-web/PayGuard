package com.payguard.persistence.repository;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.persistence.entity.PaymentEventEntity;
import java.time.Instant;
import org.springframework.data.jpa.domain.Specification;

/**
 * Reusable JPA Specifications for filtering transactions and alerts.
 */
public final class PaymentEventSpecs {

    private PaymentEventSpecs() {
    }

    public static Specification<PaymentEventEntity> hasMerchantId(String merchantId) {
        return (root, query, cb) -> merchantId == null ? null : cb.equal(root.get("merchantId"), merchantId);
    }

    public static Specification<PaymentEventEntity> hasType(EventType type) {
        return (root, query, cb) -> type == null ? null : cb.equal(root.get("type"), type);
    }

    public static Specification<PaymentEventEntity> hasStatus(EventStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<PaymentEventEntity> timestampFrom(Instant from) {
        return (root, query, cb) -> from == null ? null : cb.greaterThanOrEqualTo(root.get("eventTimestamp"), from);
    }

    public static Specification<PaymentEventEntity> timestampTo(Instant to) {
        return (root, query, cb) -> to == null ? null : cb.lessThanOrEqualTo(root.get("eventTimestamp"), to);
    }
}
