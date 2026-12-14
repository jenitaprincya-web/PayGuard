package com.payguard.security;

import com.payguard.persistence.entity.UserEntity;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final PayGuardSecurityProperties properties;

    public JwtTokenService(JwtEncoder jwtEncoder, PayGuardSecurityProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
    }

    public String issueToken(UserEntity user) {
        Instant now = Instant.now();
        var claimsBuilder = JwtClaimsSet.builder()
                .issuer("payguard")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(properties.getJwtTtlSeconds()))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name());

        if (user.getMerchantId() != null) {
            claimsBuilder.claim("merchantId", user.getMerchantId());
        }

        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claimsBuilder.build())).getTokenValue();
    }
}
