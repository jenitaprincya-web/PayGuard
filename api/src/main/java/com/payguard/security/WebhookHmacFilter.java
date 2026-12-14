package com.payguard.security;

import com.payguard.observability.PayGuardMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates /v1/webhooks/{provider} calls using HMAC-SHA256 signatures and timestamp replay guard.
 */
public class WebhookHmacFilter extends OncePerRequestFilter {

    private static final String WEBHOOK_PREFIX = "/v1/webhooks/";
    private final HmacWebhookVerifier verifier;
    private final PayGuardMetrics metrics;

    public WebhookHmacFilter(HmacWebhookVerifier verifier, PayGuardMetrics metrics) {
        this.verifier = verifier;
        this.metrics = metrics;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(WEBHOOK_PREFIX);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        var wrappedRequest = new CachedBodyHttpServletRequest(request);
        String provider = request.getRequestURI().substring(WEBHOOK_PREFIX.length());
        int slashIdx = provider.indexOf('/');
        if (slashIdx >= 0) {
            provider = provider.substring(0, slashIdx);
        }

        String signature = request.getHeader("X-Signature");
        String timestamp = request.getHeader("X-Timestamp");
        String body = wrappedRequest.getCachedBodyAsString();

        if (!verifier.verify(provider, body, signature, timestamp)) {
            if (metrics != null) {
                metrics.recordWebhookRejected(provider);
            }
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Invalid or expired webhook signature\"}");
            return;
        }

        var auth = new UsernamePasswordAuthenticationToken(
                "provider:" + provider,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + Role.PROVIDER.name()))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        filterChain.doFilter(wrappedRequest, response);
    }
}
