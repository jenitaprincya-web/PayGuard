package com.payguard.review;

import com.payguard.audit.AuditService;
import com.payguard.common.exception.ResourceNotFoundException;
import com.payguard.persistence.entity.ApiKeyEntity;
import com.payguard.persistence.repository.ApiKeyRepository;
import com.payguard.persistence.repository.MerchantRepository;
import com.payguard.security.ApiKeyHashUtil;
import com.payguard.security.Role;
import com.payguard.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/merchants/{merchantId}/api-keys")
@Tag(name = "Merchant API Keys", description = "Create, list, and revoke merchant ingestion API keys")
public class MerchantApiKeyController {

    private final MerchantRepository merchantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final AuditService auditService;

    public MerchantApiKeyController(
            MerchantRepository merchantRepository,
            ApiKeyRepository apiKeyRepository,
            AuditService auditService
    ) {
        this.merchantRepository = merchantRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.auditService = auditService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MERCHANT_ADMIN', 'PLATFORM_ADMIN')")
    @Transactional
    @Operation(summary = "Generate a new hashed API key for a merchant (plaintext shown once)")
    public ResponseEntity<ApiKeyCreatedResponse> createKey(
            @PathVariable String merchantId,
            @Valid @RequestBody CreateApiKeyRequest request
    ) {
        assertMerchantAccess(merchantId);
        if (!merchantRepository.existsById(merchantId)) {
            throw new ResourceNotFoundException("Merchant not found: " + merchantId);
        }

        String rawKey = ApiKeyHashUtil.generateRawKey();
        String prefix = ApiKeyHashUtil.prefixOf(rawKey);
        String hash = ApiKeyHashUtil.sha256Hex(rawKey);

        ApiKeyEntity saved = apiKeyRepository.save(
                new ApiKeyEntity(null, merchantId, prefix, hash, request.label().trim())
        );

        auditService.record("API_KEY_CREATED", "API_KEY", saved.getId().toString(), "merchantId=" + merchantId);

        return ResponseEntity.status(HttpStatus.CREATED).body(new ApiKeyCreatedResponse(
                saved.getId(),
                saved.getMerchantId(),
                saved.getLabel(),
                saved.getKeyPrefix(),
                rawKey,
                saved.getCreatedAt()
        ));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MERCHANT_ADMIN', 'PLATFORM_ADMIN')")
    @Operation(summary = "List API key metadata for a merchant")
    public List<ApiKeySummary> listKeys(@PathVariable String merchantId) {
        assertMerchantAccess(merchantId);
        return apiKeyRepository.findByMerchantIdOrderByCreatedAtDesc(merchantId).stream()
                .map(k -> new ApiKeySummary(k.getId(), k.getLabel(), k.getKeyPrefix(), k.isActive(), k.getCreatedAt(), k.getRevokedAt()))
                .toList();
    }

    @DeleteMapping("/{keyId}")
    @PreAuthorize("hasAnyRole('MERCHANT_ADMIN', 'PLATFORM_ADMIN')")
    @Transactional
    @Operation(summary = "Revoke a merchant API key")
    public ResponseEntity<Void> revokeKey(@PathVariable String merchantId, @PathVariable UUID keyId) {
        assertMerchantAccess(merchantId);
        ApiKeyEntity key = apiKeyRepository.findById(keyId)
                .filter(k -> k.getMerchantId().equals(merchantId))
                .orElseThrow(() -> new ResourceNotFoundException("API key not found: " + keyId));
        key.revoke();
        apiKeyRepository.save(key);
        auditService.record("API_KEY_REVOKED", "API_KEY", keyId.toString(), "merchantId=" + merchantId);
        return ResponseEntity.noContent().build();
    }

    private void assertMerchantAccess(String merchantId) {
        SecurityUtils.currentUser().ifPresent(user -> {
            if (user.role() == Role.MERCHANT_ADMIN && !merchantId.equals(user.merchantId())) {
                throw new AccessDeniedException("Cannot access another merchant's API keys");
            }
        });
    }

    public record CreateApiKeyRequest(@NotBlank String label) {
    }

    public record ApiKeyCreatedResponse(
            UUID id,
            String merchantId,
            String label,
            String keyPrefix,
            String rawApiKey,
            Instant createdAt
    ) {
    }

    public record ApiKeySummary(
            UUID id,
            String label,
            String keyPrefix,
            boolean active,
            Instant createdAt,
            Instant revokedAt
    ) {
    }
}
