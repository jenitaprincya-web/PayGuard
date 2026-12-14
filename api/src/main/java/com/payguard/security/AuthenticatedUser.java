package com.payguard.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String email,
        Role role,
        String merchantId
) {
}
