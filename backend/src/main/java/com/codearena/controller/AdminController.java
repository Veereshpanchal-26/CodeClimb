package com.codearena.controller;

import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AdminController
 * 
 * Base administrative controller for CodeClimb.
 * All endpoints under /api/admin/** require the ADMIN role, enforced via
 * both Spring Security request matchers (hasRole("ADMIN")) and method-level
 * authorization (@PreAuthorize("hasRole('ADMIN')")).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    /**
     * Diagnostic endpoint for admin session verification.
     * Returns 200 OK with role confirmation for authenticated ADMIN users.
     * Returns 401 Unauthorized for unauthenticated callers.
     * Returns 403 Forbidden for authenticated STUDENT users.
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAdminStatus(Authentication authentication) {
        String username = (authentication != null) ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(Map.of(
            "status", "ACTIVE",
            "role", "ADMIN",
            "username", username,
            "message", "Admin security foundation active.",
            "timestamp", LocalDateTime.now()
        ));
    }
}

