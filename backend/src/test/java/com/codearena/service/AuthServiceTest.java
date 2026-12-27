package com.codearena.service;

import com.codearena.dto.LoginRequest;
import com.codearena.dto.LoginResponse;
import com.codearena.dto.RegisterRequest;
import com.codearena.dto.UserResponse;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setId(10L);
        sampleUser.setFullName("Taylor Swift");
        sampleUser.setEmail("taylor@example.com");
        sampleUser.setUsername("taylor_dev");
        sampleUser.setPasswordHash("$2a$10$hashedPasswordValueFromBcrypt123");
        sampleUser.setRole("STUDENT");
        sampleUser.setCreatedAt(LocalDateTime.now());
    }

    @Test
    @DisplayName("Login with valid email and password succeeds and returns JWT and user details")
    void testLoginWithEmailSuccess() {
        LoginRequest request = new LoginRequest("taylor@example.com", "SecretPass123");

        when(userRepository.findByEmailIgnoreCase("taylor@example.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("SecretPass123", sampleUser.getPasswordHash())).thenReturn(true);
        when(jwtService.generateToken(sampleUser)).thenReturn("mock.jwt.token");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        LoginResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("mock.jwt.token", response.getToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(86400L, response.getExpiresIn());
        assertEquals("Login successful.", response.getMessage());
        assertNotNull(response.getUser());
        assertEquals(10L, response.getUser().getId());
        assertEquals("taylor@example.com", response.getUser().getEmail());
        assertEquals("taylor_dev", response.getUser().getUsername());
        assertEquals("Taylor Swift", response.getUser().getFullName());
        assertEquals("STUDENT", response.getUser().getRole());
    }

    @Test
    @DisplayName("Login with valid username and password succeeds and returns JWT")
    void testLoginWithUsernameSuccess() {
        LoginRequest request = new LoginRequest("taylor_dev", "SecretPass123");

        // First lookup by email returns empty, second by username returns user
        when(userRepository.findByEmailIgnoreCase("taylor_dev")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("taylor_dev")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("SecretPass123", sampleUser.getPasswordHash())).thenReturn(true);
        when(jwtService.generateToken(sampleUser)).thenReturn("mock.jwt.token.username");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        LoginResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("mock.jwt.token.username", response.getToken());
        assertEquals("taylor_dev", response.getUser().getUsername());
        verify(userRepository).findByEmailIgnoreCase("taylor_dev");
        verify(userRepository).findByUsernameIgnoreCase("taylor_dev");
    }

    @Test
    @DisplayName("Login with incorrect password throws InvalidCredentialsException with generic message")
    void testLoginWithIncorrectPassword() {
        LoginRequest request = new LoginRequest("taylor_dev", "WrongPassword");

        when(userRepository.findByEmailIgnoreCase("taylor_dev")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("taylor_dev")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("WrongPassword", sampleUser.getPasswordHash())).thenReturn(false);

        InvalidCredentialsException ex = assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        assertEquals("Invalid email/username or password.", ex.getMessage());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("Login with unknown user throws InvalidCredentialsException with identical generic message")
    void testLoginWithUnknownUser() {
        LoginRequest request = new LoginRequest("unknown_user", "AnyPassword");

        when(userRepository.findByEmailIgnoreCase("unknown_user")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("unknown_user")).thenReturn(Optional.empty());

        InvalidCredentialsException ex = assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        assertEquals("Invalid email/username or password.", ex.getMessage());
        verify(passwordEncoder, never()).matches(any(), any());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("Login with missing emailOrUsername throws ValidationException")
    void testLoginMissingEmailOrUsername() {
        LoginRequest request = new LoginRequest("   ", "ValidPassword");

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> authService.login(request)
        );

        assertEquals("Email or username is required.", ex.getMessage());
    }

    @Test
    @DisplayName("Login with missing password throws ValidationException")
    void testLoginMissingPassword() {
        LoginRequest request = new LoginRequest("taylor_dev", "");

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> authService.login(request)
        );

        assertEquals("Password is required.", ex.getMessage());
    }

    @Test
    @DisplayName("Login with null request throws ValidationException")
    void testLoginNullRequest() {
        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> authService.login(null)
        );

        assertEquals("Login request cannot be empty.", ex.getMessage());
    }

    @Test
    @DisplayName("Registration rejects passwords shorter than 8 characters and accepts 8 characters")
    void testRegisterPasswordMinimumLength() {
        RegisterRequest sevenChars = new RegisterRequest(
                "Taylor Swift", "taylor@example.com", "taylor_dev", "Pass123", "Pass123"
        );
        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> authService.registerStudent(sevenChars)
        );
        assertEquals("Password must be at least 8 characters long.", ex.getMessage());
        verify(userRepository, never()).save(any());

        RegisterRequest eightChars = new RegisterRequest(
                "Taylor Swift", "taylor@example.com", "taylor_dev", "Pass1234", "Pass1234"
        );
        when(userRepository.existsByEmailIgnoreCase("taylor@example.com")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("taylor_dev")).thenReturn(false);
        when(passwordEncoder.encode("Pass1234")).thenReturn("$2a$10$hashed8");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(55L);
            return u;
        });

        UserResponse created = authService.registerStudent(eightChars);
        assertEquals(55L, created.getId());
        assertEquals("STUDENT", created.getRole());
    }
}

