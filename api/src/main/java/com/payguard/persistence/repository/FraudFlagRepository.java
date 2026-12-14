package com.payguard.persistence.repository;

import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.review.ReviewStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudFlagRepository extends JpaRepository<FraudFlagEntity, UUID> {

    Optional<FraudFlagEntity> findByEventEventId(UUID eventId);

    @EntityGraph(attributePaths = "event")
    Page<FraudFlagEntity> findByReviewStatusOrderByCreatedAtDesc(ReviewStatus reviewStatus, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "event")
    Page<FraudFlagEntity> findAll(Pageable pageable);
}
