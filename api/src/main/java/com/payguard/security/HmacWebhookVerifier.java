package com.payguard.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Verifies provider webhook HMAC-SHA256 signatures and enforces a 300-second replay window.
 */
@Component
public class HmacWebhookVerifier {

    private static final long MAX_CLOCK_SKEW_SECONDS = 300;
    private final PayGuardSecurityProperties properties;
    private final Clock clock;

    @Autowired
    public HmacWebhookVerifier(PayGuardSecurityProperties properties) {
        this(properties, Clock.systemUTC());
    }

    HmacWebhookVerifier(PayGuardSecurityProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public boolean verify(String provider, String body, String signatureHex, String timestampHeader) {
        if (provider == null || body == null || signatureHex == null || timestampHeader == null) {
            return false;
        }
        String secret = properties.getWebhookSecrets().get(provider.trim().toLowerCase(Locale.ROOT));
        if (secret == null || secret.isBlank()) {
            return false;
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException e) {
            return false;
        }

        long now = Instant.now(clock).getEpochSecond();
        if (Math.abs(now - timestamp) > MAX_CLOCK_SKEW_SECONDS) {
            return false;
        }

        try {
            byte[] expected = computeHmac(secret, timestamp + "." + body);
            byte[] provided = HexFormat.of().parseHex(signatureHex.trim().toLowerCase(Locale.ROOT));
            return MessageDigest.isEqual(provided, expected);
        } catch (Exception e) {
            return false;
        }
    }

    public static String sign(String secret, long timestamp, String body) {
        try {
            return HexFormat.of().formatHex(computeHmac(secret, timestamp + "." + body));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute HMAC signature", e);
        }
    }

    private static byte[] computeHmac(String secret, String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
    }
}
