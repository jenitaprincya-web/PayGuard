package com.payguard.review;

import com.payguard.audit.AuditService;
import com.payguard.common.exception.BadRequestException;
import com.payguard.persistence.entity.MerchantEntity;
import com.payguard.persistence.entity.UserEntity;
import com.payguard.persistence.repository.MerchantRepository;
import com.payguard.persistence.repository.UserRepository;
import com.payguard.security.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin")
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
@Tag(name = "Platform Admin", description = "Merchant and user management endpoints")
public class AdminController {

    private final MerchantRepository merchantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminController(
            MerchantRepository merchantRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.merchantRepository = merchantRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @PostMapping("/merchants")
    @Transactional
    @Operation(summary = "Register a new merchant")
    public ResponseEntity<MerchantEntity> createMerchant(@Valid @RequestBody CreateMerchantRequest request) {
        if (merchantRepository.existsById(request.id())) {
            throw new BadRequestException("Merchant already exists: " + request.id());
        }
        MerchantEntity saved = merchantRepository.save(new MerchantEntity(request.id().trim(), request.name().trim()));
        auditService.record("MERCHANT_CREATED", "MERCHANT", saved.getId(), saved.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/merchants")
    @Operation(summary = "List all registered merchants")
    public List<MerchantEntity> listMerchants() {
        return merchantRepository.findAll();
    }

    @PostMapping("/users")
    @Transactional
    @Operation(summary = "Create a staff user with an RBAC role")
    public ResponseEntity<UserSummary> createUser(@Valid @RequestBody CreateUserRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("User already exists: " + email);
        }
        if (request.role() == Role.MERCHANT_ADMIN
                && (request.merchantId() == null || !merchantRepository.existsById(request.merchantId()))) {
            throw new BadRequestException("MERCHANT_ADMIN requires a valid merchantId");
        }

        UserEntity saved = userRepository.save(new UserEntity(
                null,
                email,
                passwordEncoder.encode(request.password()),
                request.role(),
                request.merchantId()
        ));
        auditService.record("USER_CREATED", "USER", saved.getId().toString(), "role=" + saved.getRole());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserSummary(saved.getId(), saved.getEmail(), saved.getRole(), saved.getMerchantId(), saved.getCreatedAt()));
    }

    public record CreateMerchantRequest(@NotBlank String id, @NotBlank String name) {
    }

    public record CreateUserRequest(
            @Email @NotBlank String email,
            @NotBlank String password,
            @NotNull Role role,
            String merchantId
    ) {
    }

    public record UserSummary(UUID id, String email, Role role, String merchantId, Instant createdAt) {
    }
}
