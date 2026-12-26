package com.payflow.wallet.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef";

    private final JwtService jwtService = new JwtService(SECRET, 3_600_000);

    @Test
    void generatesTokenAndExtractsUsername() {
        String token = jwtService.generateToken("a@x.com");

        assertEquals("a@x.com", jwtService.extractUsername(token));
        assertTrue(jwtService.isValid(token, "a@x.com"));
    }

    @Test
    void rejectsTokenForDifferentUser() {
        String token = jwtService.generateToken("a@x.com");

        assertFalse(jwtService.isValid(token, "other@x.com"));
    }

    @Test
    void rejectsGarbageToken() {
        assertFalse(jwtService.isValid("not-a-real-token", "a@x.com"));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService shortLived = new JwtService(SECRET, -1_000);
        String token = shortLived.generateToken("a@x.com");

        assertFalse(shortLived.isValid(token, "a@x.com"));
    }
}
