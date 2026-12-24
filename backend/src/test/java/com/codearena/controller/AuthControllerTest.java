package com.codearena.controller;

import com.codearena.dto.LoginRequest;
import com.codearena.dto.LoginResponse;
import com.codearena.dto.RegisterRequest;
import com.codearena.dto.UserResponse;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.service.AuthService;
import com.codearena.service.JwtService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AuthController Unit Tests
 * 
 * Verifies endpoint routing, JSON serialization, and HTTP status codes
 * using MockMvc without starting the full server or touching the real database.
 */
@WebMvcTest(AuthController.class)
@Import(GlobalExceptionHandler.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    @DisplayName("POST /api/auth/register returns 201 Created and safe UserResponse when valid")
    void testRegisterSuccess() throws Exception {
        UserResponse mockResponse = new UserResponse(
                1L,
                "Alex Johnson",
                "alex@example.com",
                "alex_coder",
                "STUDENT",
                LocalDateTime.now(),
                "Student registered successfully."
        );

        when(authService.registerStudent(any(RegisterRequest.class))).thenReturn(mockResponse);

        String requestJson = """
            {
                "fullName": "Alex Johnson",
                "email": "alex@example.com",
                "username": "alex_coder",
                "password": "Password123",
                "confirmPassword": "Password123"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alex Johnson"))
                .andExpect(jsonPath("$.email").value("alex@example.com"))
                .andExpect(jsonPath("$.username").value("alex_coder"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/auth/register returns 400 Bad Request when ValidationException is thrown")
    void testRegisterValidationError() throws Exception {
        when(authService.registerStudent(any(RegisterRequest.class)))
                .thenThrow(new ValidationException("Passwords do not match."));

        String requestJson = """
            {
                "fullName": "Alex Johnson",
                "email": "alex@example.com",
                "username": "alex_coder",
                "password": "Password123",
                "confirmPassword": "DifferentPassword"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Passwords do not match."))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));
    }

    @Test
    @DisplayName("POST /api/auth/register returns 409 Conflict when DuplicateResourceException is thrown")
    void testRegisterDuplicateError() throws Exception {
        when(authService.registerStudent(any(RegisterRequest.class)))
                .thenThrow(new DuplicateResourceException("An account with this email address already exists."));

        String requestJson = """
            {
                "fullName": "Alex Johnson",
                "email": "alex@example.com",
                "username": "alex_coder",
                "password": "Password123",
                "confirmPassword": "Password123"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("An account with this email address already exists."))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 200 OK and LoginResponse with JWT and safe user on valid credentials")
    void testLoginSuccess() throws Exception {
        UserResponse userResponse = new UserResponse(
                1L,
                "Alex Johnson",
                "alex@example.com",
                "alex_coder",
                "STUDENT",
                LocalDateTime.now(),
                "User authenticated successfully."
        );
        LoginResponse mockLoginResponse = new LoginResponse(
                "mocked.jwt.token",
                "Bearer",
                86400L,
                userResponse,
                "Login successful."
        );

        when(authService.login(any(LoginRequest.class))).thenReturn(mockLoginResponse);

        String requestJson = """
            {
                "emailOrUsername": "alex@example.com",
                "password": "Password123"
            }
            """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mocked.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(86400))
                .andExpect(jsonPath("$.message").value("Login successful."))
                .andExpect(jsonPath("$.user.id").value(1))
                .andExpect(jsonPath("$.user.fullName").value("Alex Johnson"))
                .andExpect(jsonPath("$.user.email").value("alex@example.com"))
                .andExpect(jsonPath("$.user.username").value("alex_coder"))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/auth/login returns 400 Bad Request when ValidationException is thrown")
    void testLoginValidationError() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new ValidationException("Email or username is required."));

        String requestJson = """
            {
                "emailOrUsername": "",
                "password": "Password123"
            }
            """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Email or username is required."))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 401 Unauthorized when InvalidCredentialsException is thrown")
    void testLoginInvalidCredentialsError() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException("Invalid email/username or password."));

        String requestJson = """
            {
                "emailOrUsername": "alex@example.com",
                "password": "WrongPassword"
            }
            """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid email/username or password."))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }
}

