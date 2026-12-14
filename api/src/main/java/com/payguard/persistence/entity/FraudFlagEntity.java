package com.payguard.persistence.entity;

import com.payguard.review.ReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "fraud_flags")
public class FraudFlagEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false, unique = true)
    private PaymentEventEntity event;

    @Column(name = "score", nullable = false)
    private double score;

    @Column(name = "reasons", columnDefinition = "TEXT")
    private String reasons;

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", length = 24, nullable = false)
    private ReviewStatus reviewStatus = ReviewStatus.OPEN;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FraudFlagEntity() {
    }

    public FraudFlagEntity(UUID id, PaymentEventEntity event, double score, String reasons, String explanation) {
        this.id = id;
        this.event = event;
        this.score = score;
        this.reasons = reasons;
        this.explanation = explanation;
        this.reviewStatus = ReviewStatus.OPEN;
    }

    @PrePersist
    void onCreate() {
        var now = Instant.now();
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void markReviewed(ReviewStatus status, UUID reviewerId) {
        this.reviewStatus = status;
        this.reviewedBy = reviewerId;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public PaymentEventEntity getEvent() {
        return event;
    }

    public double getScore() {
        return score;
    }

    public String getReasons() {
        return reasons;
    }

    public String getExplanation() {
        return explanation;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
