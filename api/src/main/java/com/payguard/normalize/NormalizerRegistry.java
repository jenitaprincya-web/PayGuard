package com.payguard.normalize;

import com.payguard.common.exception.UnsupportedProviderException;
import com.payguard.common.model.PaymentEvent;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Dispatches normalization to the matching provider strategy.
 */
@Component
public class NormalizerRegistry {

    private final Map<String, EventNormalizer> normalizers;

    public NormalizerRegistry(List<EventNormalizer> strategies) {
        this.normalizers = strategies.stream()
                .collect(Collectors.toUnmodifiableMap(
                        n -> n.providerKey().toLowerCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    public PaymentEvent normalize(String provider, String rawJson) {
        String key = provider == null ? "" : provider.trim().toLowerCase(Locale.ROOT);
        EventNormalizer normalizer = normalizers.get(key);
        if (normalizer == null) {
            throw new UnsupportedProviderException(provider);
        }
        return normalizer.normalize(rawJson);
    }
}
