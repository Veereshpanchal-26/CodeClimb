package com.codearena.service;

import com.codearena.entity.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private User testUser;

    @BeforeEach
    void setUp() {
        // Use a test secret and 1-hour expiration
        jwtService = new JwtService("TestSecretKeyForCodeClimbUnitTestsMustBeLongEnough123!", 3600000L);

        testUser = new User();
        testUser.setId(42L);
        testUser.setFullName("Alex Johnson");
        testUser.setEmail("alex@example.com");
        testUser.setUsername("alex_coder");
        testUser.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz123456");
        testUser.setRole("STUDENT");
    }

    @Test
    @DisplayName("generateToken creates a non-empty signed JWT token")
    void testGenerateToken() {
        String token = jwtService.generateToken(testUser);

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertEquals(3, token.split("\\.").length, "JWT must consist of header, payload, and signature");
    }

    @Test
    @DisplayName("extractUsername correctly extracts subject from generated token")
    void testExtractUsername() {
        String token = jwtService.generateToken(testUser);
        String username = jwtService.extractUsername(token);

        assertEquals("alex_coder", username);
    }

    @Test
    @DisplayName("extractClaims includes userId, email, role, and fullName")
    void testExtractClaims() {
        String token = jwtService.generateToken(testUser);
        Claims claims = jwtService.extractClaims(token);

        assertEquals("alex_coder", claims.getSubject());
        assertEquals(42, claims.get("userId", Integer.class));
        assertEquals("alex@example.com", claims.get("email", String.class));
        assertEquals("STUDENT", claims.get("role", String.class));
        assertEquals("Alex Johnson", claims.get("fullName", String.class));
    }

    @Test
    @DisplayName("validateToken returns true for valid token and false for tampered token")
    void testValidateToken() {
        String token = jwtService.generateToken(testUser);
        assertTrue(jwtService.validateToken(token));

        // Tamper with signature
        String tamperedToken = token.substring(0, token.length() - 5) + "abcde";
        assertFalse(jwtService.validateToken(tamperedToken));
    }

    @Test
    @DisplayName("JwtService rejects null, blank, or short (<32 byte) secrets and accepts 32-byte secrets")
    void testRejectsNullBlankOrShortSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(null, 3600000L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService("", 3600000L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService("   ", 3600000L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short-secret", 3600000L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService("a".repeat(31), 3600000L));

        JwtService exactMin = new JwtService("b".repeat(32), 3600000L);
        assertNotNull(exactMin.generateToken(testUser));
    }
}

