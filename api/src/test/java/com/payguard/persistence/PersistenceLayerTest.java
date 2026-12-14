package com.payguard.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.payguard.common.model.EventStatus;
import com.payguard.common.model.EventType;
import com.payguard.common.model.PaymentEvent;
import com.payguard.persistence.entity.FraudFlagEntity;
import com.payguard.persistence.entity.PaymentEventEntity;
import com.payguard.persistence.entity.ReviewNoteEntity;
import com.payguard.persistence.entity.UserEntity;
import com.payguard.persistence.repository.FraudFlagRepository;
import com.payguard.persistence.repository.MerchantRepository;
import com.payguard.persistence.repository.PaymentEventRepository;
import com.payguard.persistence.repository.PaymentEventSpecs;
import com.payguard.persistence.repository.ReviewNoteRepository;
import com.payguard.persistence.repository.UserRepository;
import com.payguard.review.ReviewStatus;
import com.payguard.security.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:payguard_persistence;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
class PersistenceLayerTest {

    @Autowired
    private MerchantRepository merchantRepo;

    @Autowired
    private PaymentEventRepository eventRepo;

    @Autowired
    private FraudFlagRepository fraudFlagRepo;

    @Autowired
    private ReviewNoteRepository reviewNoteRepo;

    @Autowired
    private UserRepository userRepo;

    @Test
    void seededMerchantsAreLoadedByFlyway() {
        assertThat(merchantRepo.findById("M-1042")).isPresent();
        assertThat(merchantRepo.findById("M-2001")).isPresent();
    }

    @Test
    void filtersFailedEventsWithPagination() {
        var now = Instant.parse("2026-12-10T10:15:30Z");
        var failed = new PaymentEvent(
                UUID.randomUUID(), "UPI_X", "M-1042",
                EventType.TXN, EventStatus.FAILED,
                new BigDecimal("12500.00"), "INR", 840, "BANK_TIMEOUT", now
        );
        var success = new PaymentEvent(
                UUID.randomUUID(), "CARD_GW", "M-1042",
                EventType.TXN, EventStatus.SUCCESS,
                new BigDecimal("500.00"), "INR", 120, null, now.minusSeconds(60)
        );

        eventRepo.save(PaymentEventEntity.from(failed, "{\"raw\":1}"));
        eventRepo.save(PaymentEventEntity.from(success, "{\"raw\":2}"));

        Specification<PaymentEventEntity> spec = Specification
                .where(PaymentEventSpecs.hasMerchantId("M-1042"))
                .and(PaymentEventSpecs.hasStatus(EventStatus.FAILED))
                .and(PaymentEventSpecs.timestampFrom(now.minusSeconds(30)));

        var page = eventRepo.findAll(spec, PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().getErrorCode()).isEqualTo("BANK_TIMEOUT");
        assertThat(eventRepo.existsByEventId(failed.eventId())).isTrue();
    }

    @Test
    void savesFraudFlagAndReviewNotes() {
        var agent = userRepo.save(new UserEntity(
                null, "agent@payguard.dev", "hashed", Role.SUPPORT_AGENT, null
        ));
        var event = eventRepo.save(PaymentEventEntity.from(
                new PaymentEvent(
                        UUID.randomUUID(), "UPI_X", "M-1042",
                        EventType.TXN, EventStatus.SUCCESS,
                        new BigDecimal("95000.00"), "INR", 220, null,
                        Instant.parse("2026-12-10T23:30:00Z")
                ),
                "{}"
        ));

        var flag = fraudFlagRepo.save(new FraudFlagEntity(
                null, event, 0.92, "high_amount,late_night", "High-value late-night transfer."
        ));
        reviewNoteRepo.save(new ReviewNoteEntity(null, flag, agent.getId(), "Called customer to verify."));
        flag.markReviewed(ReviewStatus.APPROVED, agent.getId());
        fraudFlagRepo.save(flag);

        var openOrAll = fraudFlagRepo.findAll(PageRequest.of(0, 10));
        assertThat(openOrAll.getContent()).hasSize(1);
        assertThat(openOrAll.getContent().getFirst().getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(reviewNoteRepo.findByFraudFlagIdOrderByCreatedAtAsc(flag.getId())).hasSize(1);
    }
}
