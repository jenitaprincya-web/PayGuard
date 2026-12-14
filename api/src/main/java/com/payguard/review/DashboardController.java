package com.payguard.review;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.repository.PaymentEventRepository;
import com.payguard.persistence.repository.PaymentEventSpecs;
import com.payguard.review.DashboardDtos.TransactionDto;
import com.payguard.security.Role;
import com.payguard.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1")
@Tag(name = "Dashboard", description = "Merchant and support query endpoints")
public class DashboardController {

    private final PaymentEventRepository eventRepository;

    public DashboardController(PaymentEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @GetMapping("/transactions")
    @PreAuthorize("hasAnyRole('MERCHANT_ADMIN', 'PLATFORM_ADMIN')")
    @Operation(summary = "Query transactions with status, time range, and pagination")
    public Page<TransactionDto> getTransactions(
            @RequestParam(required = false) EventStatus status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String merchantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String scopedMerchant = resolveMerchantScope(merchantId);
        Specification<PaymentEventEntity> spec = Specification
                .where(PaymentEventSpecs.hasMerchantId(scopedMerchant))
                .and(PaymentEventSpecs.hasStatus(status))
                .and(PaymentEventSpecs.timestampFrom(from))
                .and(PaymentEventSpecs.timestampTo(to));

        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "eventTimestamp"));
        return eventRepository.findAll(spec, pageable).map(TransactionDto::from);
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('MERCHANT_ADMIN', 'SUPPORT_AGENT', 'PLATFORM_ADMIN')")
    @Operation(summary = "List provider outage and payment failure alerts")
    public Page<TransactionDto> getAlerts(
            @RequestParam(defaultValue = "true") boolean open,
            @RequestParam(required = false) String merchantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String scopedMerchant = resolveMerchantScope(merchantId);
        Specification<PaymentEventEntity> spec = Specification
                .where(PaymentEventSpecs.hasType(EventType.ALERT))
                .and(PaymentEventSpecs.hasMerchantId(scopedMerchant));

        if (open) {
            spec = spec.and((root, query, cb) -> root.get("status").in(EventStatus.FAILED, EventStatus.PENDING));
        }

        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "eventTimestamp"));
        return eventRepository.findAll(spec, pageable).map(TransactionDto::from);
    }

    private String resolveMerchantScope(String requestedMerchantId) {
        return SecurityUtils.currentUser()
                .filter(u -> u.role() == Role.MERCHANT_ADMIN)
                .map(u -> u.merchantId())
                .orElse(requestedMerchantId);
    }
}
