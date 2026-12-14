package com.payguard.security;

import com.payguard.persistence.entity.UserEntity;
import com.payguard.persistence.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Optionally creates an initial PLATFORM_ADMIN user from environment variables when configured.
 */
@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public BootstrapAdminRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${payguard.bootstrap.admin-email:}") String adminEmail,
            @Value("${payguard.bootstrap.admin-password:}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        String normalized = adminEmail.trim().toLowerCase();
        if (!userRepository.existsByEmail(normalized)) {
            userRepository.save(new UserEntity(
                    null,
                    normalized,
                    passwordEncoder.encode(adminPassword),
                    Role.PLATFORM_ADMIN,
                    null
            ));
            log.info("Bootstrapped initial PLATFORM_ADMIN user: {}", normalized);
        }
    }
}
