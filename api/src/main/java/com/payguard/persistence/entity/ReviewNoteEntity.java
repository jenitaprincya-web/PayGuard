package com.payguard.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "review_notes")
public class ReviewNoteEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fraud_flag_id", nullable = false)
    private FraudFlagEntity fraudFlag;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "note", columnDefinition = "TEXT", nullable = false)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReviewNoteEntity() {
    }

    public ReviewNoteEntity(UUID id, FraudFlagEntity fraudFlag, UUID authorId, String note) {
        this.id = id;
        this.fraudFlag = fraudFlag;
        this.authorId = authorId;
        this.note = note;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public FraudFlagEntity getFraudFlag() {
        return fraudFlag;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
