package com.codearena.controller;

import com.codearena.dto.LoginRequest;
import com.codearena.dto.LoginResponse;
import com.codearena.dto.RegisterRequest;
import com.codearena.dto.UserResponse;
import com.codearena.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AuthController
 * 
 * Exposes authentication and registration REST API endpoints.
 * Base URL: /api/auth
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * Constructor injection of AuthService dependency.
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Registers a new student account.
     * 
     * Endpoint: POST /api/auth/register
     * 
     * @param request JSON payload containing registration details
     * @return HTTP 201 CREATED with UserResponse (passwords are never exposed)
     */
    @PostMapping("/register")
    public ResponseEntity<UserResponse> registerStudent(@RequestBody RegisterRequest request) {
        UserResponse response = authService.registerStudent(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Authenticates a student and returns a signed JWT token and user details.
     * 
     * Endpoint: POST /api/auth/login
     * 
     * @param request JSON payload containing emailOrUsername and password
     * @return HTTP 200 OK with LoginResponse (JWT token, expiration, user info)
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> loginStudent(@RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }
}


