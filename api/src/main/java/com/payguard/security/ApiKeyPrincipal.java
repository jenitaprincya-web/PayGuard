package com.payguard.security;

public record ApiKeyPrincipal(String merchantId, String keyPrefix) {
}
