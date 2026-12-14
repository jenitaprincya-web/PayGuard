package com.payguard.normalize;

import com.payguard.common.model.PaymentEvent;

/**
 * Strategy interface for converting provider-specific JSON payloads into canonical PaymentEvents.
 */
public interface EventNormalizer {

    /**
     * Lowercase provider route identifier (e.g. "upi", "card").
     */
    String providerKey();

    PaymentEvent normalize(String rawJson);
}
