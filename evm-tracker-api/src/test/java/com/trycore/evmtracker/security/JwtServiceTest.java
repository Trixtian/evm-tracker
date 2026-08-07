package com.trycore.evmtracker.security;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("JwtService")
class JwtServiceTest {

    private static final String SECRET = "unit-test-signing-key-with-enough-entropy";
    private static final String OTHER_SECRET = "a-completely-different-key-of-the-same-size";
    private static final String ISSUER = "evm-tracker-test";
    private static final String USERNAME = "laura.gomez";
    private static final String ROLE = "GESTOR";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(propertiesWith(SECRET, ISSUER, Duration.ofHours(1)));
    }

    @Test
    @DisplayName("round-trips the subject and the role claim")
    void issuesAndReadsBackAToken() {
        String token = jwtService.issueToken(USERNAME, ROLE);

        assertAll(
                () -> assertEquals(USERNAME, jwtService.extractUsername(token).orElseThrow()),
                () -> assertEquals(ROLE, jwtService.extractRole(token).orElseThrow()));
    }

    @Test
    @DisplayName("rejects a token signed with a different key")
    void rejectsTokenSignedWithAnotherKey() {
        String foreignToken = new JwtService(propertiesWith(OTHER_SECRET, ISSUER, Duration.ofHours(1)))
                .issueToken(USERNAME, ROLE);

        assertTrue(jwtService.extractUsername(foreignToken).isEmpty());
    }

    @Test
    @DisplayName("rejects a token issued by a different issuer")
    void rejectsTokenFromAnotherIssuer() {
        String foreignToken = new JwtService(propertiesWith(SECRET, "someone-else", Duration.ofHours(1)))
                .issueToken(USERNAME, ROLE);

        assertTrue(jwtService.extractUsername(foreignToken).isEmpty());
    }

    @Test
    @DisplayName("rejects an already expired token")
    void rejectsExpiredToken() {
        // A negative lifetime produces a token whose expiry is already in the past.
        JwtService expiredIssuer = new JwtService(
                propertiesWith(SECRET, ISSUER, Duration.ofSeconds(-60)));

        assertTrue(jwtService.extractUsername(expiredIssuer.issueToken(USERNAME, ROLE)).isEmpty());
    }

    @ParameterizedTest(name = "rejects malformed input \"{0}\"")
    @ValueSource(strings = {"", "not-a-token", "a.b.c", "eyJhbGciOiJIUzI1NiJ9.payload"})
    void rejectsMalformedToken(String malformedToken) {
        assertAll(
                () -> assertTrue(jwtService.extractUsername(malformedToken).isEmpty()),
                () -> assertTrue(jwtService.extractRole(malformedToken).isEmpty()));
    }

    @Test
    @DisplayName("exposes the configured lifetime so the API can report it to the client")
    void exposesConfiguredExpiration() {
        assertEquals(Duration.ofHours(1), jwtService.expiration());
    }

    @Test
    @DisplayName("two tokens for different users are not interchangeable")
    void doesNotConfuseSubjects() {
        String first = jwtService.issueToken(USERNAME, ROLE);
        String second = jwtService.issueToken("other.user", "ADMIN");

        assertFalse(first.equals(second));
        assertEquals("other.user", jwtService.extractUsername(second).orElseThrow());
    }

    private JwtProperties propertiesWith(String secret, String issuer, Duration expiration) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setIssuer(issuer);
        properties.setExpiration(expiration);
        return properties;
    }
}
