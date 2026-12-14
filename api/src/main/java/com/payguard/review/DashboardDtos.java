package com.payguard.review;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.entity.ReviewNoteEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record TransactionDto(
            UUID eventId,
            String provider,
            String merchantId,
            EventType type,
            EventStatus status,
            BigDecimal amount,
            String currency,
            Integer latencyMs,
            String errorCode,
            Instant timestamp
    ) {
        public static TransactionDto from(PaymentEventEntity e) {
            return new TransactionDto(
                    e.getEventId(),
                    e.getProvider(),
                    e.getMerchantId(),
                    e.getType(),
                    e.getStatus(),
                    e.getAmount(),
                    e.getCurrency(),
                    e.getLatencyMs(),
                    e.getErrorCode(),
                    e.getEventTimestamp()
            );
        }
    }

    public record ReviewNoteDto(UUID id, UUID authorId, String note, Instant createdAt) {
        public static ReviewNoteDto from(ReviewNoteEntity n) {
            return new ReviewNoteDto(n.getId(), n.getAuthorId(), n.getNote(), n.getCreatedAt());
        }
    }

    public record FlaggedTransactionDto(
            UUID flagId,
            UUID eventId,
            String provider,
            String merchantId,
            BigDecimal amount,
            String currency,
            EventStatus status,
            Instant eventTimestamp,
            double score,
            List<String> reasons,
            String explanation,
            ReviewStatus reviewStatus,
            UUID reviewedBy,
            List<ReviewNoteDto> notes
    ) {
        public static FlaggedTransactionDto from(FraudFlagEntity flag, List<ReviewNoteEntity> notes) {
            PaymentEventEntity ev = flag.getEvent();
            List<String> reasonList = (flag.getReasons() == null || flag.getReasons().isBlank())
                    ? List.of()
                    : Arrays.asList(flag.getReasons().split(","));
            return new FlaggedTransactionDto(
                    flag.getId(),
                    ev.getEventId(),
                    ev.getProvider(),
                    ev.getMerchantId(),
                    ev.getAmount(),
                    ev.getCurrency(),
                    ev.getStatus(),
                    ev.getEventTimestamp(),
                    flag.getScore(),
                    reasonList,
                    flag.getExplanation(),
                    flag.getReviewStatus(),
                    flag.getReviewedBy(),
                    notes.stream().map(ReviewNoteDto::from).toList()
            );
        }
    }
}
