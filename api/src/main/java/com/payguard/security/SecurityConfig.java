package com.payguard.security;

import com.payguard.observability.PayGuardMetrics;
import com.payguard.observability.RateLimitFilter;
import com.payguard.persistence.repository.ApiKeyRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(PayGuardSecurityProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            HmacWebhookVerifier hmacVerifier,
            ApiKeyRepository apiKeyRepository,
            PayGuardMetrics metrics,
            @Value("${payguard.rate-limit.enabled:true}") boolean rateLimitEnabled,
            @Value("${payguard.rate-limit.requests-per-minute:600}") long requestsPerMinute
    ) throws Exception {
        var rateLimitFilter = new RateLimitFilter(rateLimitEnabled, requestsPerMinute);
        var webhookFilter = new WebhookHmacFilter(hmacVerifier, metrics);
        var apiKeyFilter = new ApiKeyAuthFilter(apiKeyRepository);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/info",
                                "/actuator/prometheus",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v1/auth/login"
                        ).permitAll()
                        .requestMatchers("/v1/webhooks/**", "/v1/ingest/**").hasRole(Role.PROVIDER.name())
                        .anyRequest().authenticated()
                )
                .addFilterBefore(rateLimitFilter, BearerTokenAuthenticationFilter.class)
                .addFilterBefore(webhookFilter, BearerTokenAuthenticationFilter.class)
                .addFilterBefore(apiKeyFilter, BearerTokenAuthenticationFilter.class)
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                );

        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            if (role == null || role.isBlank()) {
                return List.of();
            }
            return List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }
}
