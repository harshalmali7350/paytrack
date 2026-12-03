package com.paytrack.document;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class SignedLinkServiceTest {

    private static final String SECRET = "link-secret-link-secret-link-secret-12345";
    private static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");

    private SignedLinkService at(Instant instant, String secret) {
        return new SignedLinkService(secret, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void validTokenRoundTrips() {
        SignedLinkService s = at(NOW, SECRET);
        String token = s.sign(5L, 7L, Duration.ofMinutes(15));
        SignedLinkService.Claims c = s.verify(token).orElseThrow();
        assertEquals(5L, c.invoiceId());
        assertEquals(7L, c.tenantId());
    }

    @Test
    void expiredTokenRejected() {
        String token = at(NOW, SECRET).sign(5L, 7L, Duration.ofMinutes(15));
        assertTrue(at(NOW.plus(Duration.ofMinutes(14)), SECRET).verify(token).isPresent());
        assertTrue(at(NOW.plus(Duration.ofMinutes(16)), SECRET).verify(token).isEmpty());
    }

    @Test
    void tamperedPayloadRejected() {
        SignedLinkService s = at(NOW, SECRET);
        String t5 = s.sign(5L, 7L, Duration.ofMinutes(15));
        String t6 = s.sign(6L, 7L, Duration.ofMinutes(15));
        String forged = t6.substring(0, t6.indexOf('.')) + t5.substring(t5.indexOf('.'));
        assertTrue(s.verify(forged).isEmpty());
    }

    @Test
    void wrongSecretAndGarbageRejected() {
        String token = at(NOW, SECRET).sign(5L, 7L, Duration.ofMinutes(15));
        assertTrue(at(NOW, "another-secret-another-secret-another-1").verify(token).isEmpty());
        assertTrue(at(NOW, SECRET).verify(null).isEmpty());
        assertTrue(at(NOW, SECRET).verify("").isEmpty());
        assertTrue(at(NOW, SECRET).verify("abc").isEmpty());
        assertTrue(at(NOW, SECRET).verify("abc.def").isEmpty());
    }
}

