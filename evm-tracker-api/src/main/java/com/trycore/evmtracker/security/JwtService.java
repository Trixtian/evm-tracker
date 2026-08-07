package com.trycore.evmtracker.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.trycore.evmtracker.common.SecurityConstants;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

/** Issues and verifies the signed tokens. Holds no state beyond the signing key. */
@Slf4j
@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.signingKey = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueToken(String username, String roleName) {
        Instant issuedAt = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim(SecurityConstants.ROLE_CLAIM, roleName)
                .issuer(jwtProperties.getIssuer())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(jwtProperties.getExpiration())))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Returns the subject of a valid token, or empty when the token is malformed, expired,
     * or signed with a different key. Rejection reasons are logged, never returned to the client.
     */
    public Optional<String> extractUsername(String token) {
        return parseClaims(token).map(Claims::getSubject);
    }

    public Optional<String> extractRole(String token) {
        return parseClaims(token).map(claims -> claims.get(SecurityConstants.ROLE_CLAIM, String.class));
    }

    public Duration expiration() {
        return jwtProperties.getExpiration();
    }

    private Optional<Claims> parseClaims(String token) {
        try {
            return Optional.of(Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(jwtProperties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload());
        } catch (JwtException | IllegalArgumentException exception) {
            log.debug("Rejected JWT: {}", exception.getMessage());
            return Optional.empty();
        }
    }
}
