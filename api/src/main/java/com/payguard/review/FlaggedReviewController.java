package com.payguard.review;

import com.payguard.audit.AuditService;
import com.payguard.common.exception.ResourceNotFoundException;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.ReviewNoteEntity;
import com.payguard.persistence.repository.FraudFlagRepository;
import com.payguard.persistence.repository.ReviewNoteRepository;
import com.payguard.review.DashboardDtos.FlaggedTransactionDto;
import com.payguard.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/flagged")
@Tag(name = "Fraud Review", description = "Support agent review workflow for flagged transactions")
public class FlaggedReviewController {

    private final FraudFlagRepository fraudFlagRepository;
    private final ReviewNoteRepository reviewNoteRepository;
    private final AuditService auditService;

    public FlaggedReviewController(
            FraudFlagRepository fraudFlagRepository,
            ReviewNoteRepository reviewNoteRepository,
            AuditService auditService
    ) {
        this.fraudFlagRepository = fraudFlagRepository;
        this.reviewNoteRepository = reviewNoteRepository;
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'PLATFORM_ADMIN')")
    @Operation(summary = "List flagged high-risk transactions")
    public Page<FlaggedTransactionDto> listFlagged(
            @RequestParam(required = false) ReviewStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<FraudFlagEntity> flags = (status == null)
                ? fraudFlagRepository.findAll(pageable)
                : fraudFlagRepository.findByReviewStatusOrderByCreatedAtDesc(status, pageable);

        return flags.map(flag -> FlaggedTransactionDto.from(
                flag,
                reviewNoteRepository.findByFraudFlagIdOrderByCreatedAtAsc(flag.getId())
        ));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'PLATFORM_ADMIN')")
    @Transactional
    @Operation(summary = "Update review status and attach an agent note to a flagged transaction")
    public FlaggedTransactionDto reviewFlag(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewRequest request
    ) {
        FraudFlagEntity flag = fraudFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Flagged transaction not found: " + id));

        UUID reviewerId = SecurityUtils.currentUser()
                .map(u -> u.userId())
                .orElseThrow();

        flag.markReviewed(request.reviewStatus(), reviewerId);
        fraudFlagRepository.save(flag);

        if (request.note() != null && !request.note().isBlank()) {
            reviewNoteRepository.save(new ReviewNoteEntity(null, flag, reviewerId, request.note().trim()));
        }

        auditService.record(
                "FLAG_REVIEWED",
                "FRAUD_FLAG",
                flag.getId().toString(),
                "status=" + request.reviewStatus()
        );

        List<ReviewNoteEntity> notes = reviewNoteRepository.findByFraudFlagIdOrderByCreatedAtAsc(flag.getId());
        return FlaggedTransactionDto.from(flag, notes);
    }

    public record ReviewRequest(@NotNull ReviewStatus reviewStatus, String note) {
    }
}
