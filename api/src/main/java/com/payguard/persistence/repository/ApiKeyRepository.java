package com.payguard.persistence.repository;

import com.payguard.persistence.entity.ApiKeyEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiKeyRepository extends JpaRepository<ApiKeyEntity, UUID> {

    Optional<ApiKeyEntity> findByKeyHashAndActiveTrue(String keyHash);

    List<ApiKeyEntity> findByMerchantIdOrderByCreatedAtDesc(String merchantId);
}
