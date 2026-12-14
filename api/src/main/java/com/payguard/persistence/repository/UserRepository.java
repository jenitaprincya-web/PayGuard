package com.payguard.persistence.repository;

import com.payguard.persistence.entity.UserEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByEmailAndActiveTrue(String email);

    boolean existsByEmail(String email);
}
