package com.payguard.common.exception;

public class UnsupportedProviderException extends BadRequestException {
    public UnsupportedProviderException(String provider) {
        super("Unsupported webhook provider: " + provider);
    }
}
