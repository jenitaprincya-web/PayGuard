package com.payguard.persistence.repository;

import com.payguard.persistence.entity.ReviewNoteEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewNoteRepository extends JpaRepository<ReviewNoteEntity, UUID> {

    List<ReviewNoteEntity> findByFraudFlagIdOrderByCreatedAtAsc(UUID fraudFlagId);
}
