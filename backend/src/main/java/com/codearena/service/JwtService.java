package com.codearena.service;

import com.codearena.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * JwtService
 * 
 * Generates and validates signed JSON Web Tokens (JWT) for student authentication.
 * Configured via environment variable JWT_SECRET and application properties.
 */
@Service
public class JwtService {

    public static final int MIN_SECRET_BYTES = 32;

    private final String secret;
    private final long expirationMs;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms:86400000}") long expirationMs
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret (jwt.secret / JWT_SECRET) must not be blank");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "JWT secret (jwt.secret / JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " bytes long"
            );
        }
        this.secret = secret;
        this.expirationMs = expirationMs;
    }

    /**
     * Derives a cryptographic HMAC-SHA256 signing key from the configured secret.
     * Uses SHA-256 hashing to guarantee a 256-bit key length regardless of secret input length.
     */
    private SecretKey getSigningKey() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = digest.digest(secret.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(keyBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available for JWT key generation", e);
        }
    }

    /**
     * Generates a signed JWT access token for an authenticated user.
     * 
     * Payload claims:
     * - sub: username
     * - userId: numeric user ID
     * - email: user email
     * - role: user role (e.g. STUDENT)
     * - fullName: full name of user
     * - iat: issued-at timestamp
     * - exp: expiration timestamp
     */
    public String generateToken(User user) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole())
                .claim("fullName", user.getFullName())
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Parses and returns all claims from a signed JWT.
     */
    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Extracts the subject (username) from the token.
     */
    public String extractUsername(String token) {
        return extractClaims(token).getSubject();
    }

    /**
     * Validates whether a token is correctly signed and not expired.
     */
    public boolean validateToken(String token) {
        try {
            Claims claims = extractClaims(token);
            return claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}

