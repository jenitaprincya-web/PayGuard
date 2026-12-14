package com.payguard.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<AuthenticatedUser> currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        UUID userId = UUID.fromString(jwt.getSubject());
        String email = jwt.getClaimAsString("email");
        Role role = Role.valueOf(jwt.getClaimAsString("role"));
        String merchantId = jwt.getClaimAsString("merchantId");
        return Optional.of(new AuthenticatedUser(userId, email, role, merchantId));
    }

    public static Optional<ApiKeyPrincipal> currentApiKey() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ApiKeyPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }
}
