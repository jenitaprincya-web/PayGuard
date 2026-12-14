package com.payguard.persistence.repository;

import com.payguard.common.model.EventType;
import com.payguard.persistence.entity.PaymentEventEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PaymentEventRepository
        extends JpaRepository<PaymentEventEntity, UUID>, JpaSpecificationExecutor<PaymentEventEntity> {

    boolean existsByEventId(UUID eventId);

    Page<PaymentEventEntity> findByTypeOrderByEventTimestampDesc(EventType type, Pageable pageable);
}
