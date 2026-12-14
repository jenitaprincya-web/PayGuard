package com.payguard.audit;

import com.payguard.persistence.entity.AuditLogEntity;
import com.payguard.persistence.repository.AuditLogRepository;
import com.payguard.security.SecurityUtils;
import org.springframework.stereotype.Service;

/**
 * Records sensitive actions and reads for financial compliance auditing.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(String action, String resourceType, String resourceId, String details) {
        var userOpt = SecurityUtils.currentUser();
        if (userOpt.isPresent()) {
            var user = userOpt.get();
            auditLogRepository.save(new AuditLogEntity(
                    user.userId(),
                    user.email(),
                    user.role().name(),
                    action,
                    resourceType,
                    resourceId,
                    details
            ));
            return;
        }
        var apiKeyOpt = SecurityUtils.currentApiKey();
        String actorEmail = apiKeyOpt.map(k -> "apikey:" + k.keyPrefix()).orElse("system");
        String actorRole = apiKeyOpt.isPresent() ? "PROVIDER" : "SYSTEM";
        auditLogRepository.save(new AuditLogEntity(
                null,
                actorEmail,
                actorRole,
                action,
                resourceType,
                resourceId,
                details
        ));
    }
}
