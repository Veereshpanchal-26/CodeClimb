package com.codearena.service;

import com.codearena.entity.User;
import com.codearena.exception.ValidationException;
import com.codearena.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminProvisioningServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminProvisioningService adminProvisioningService;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("hasAnyAdmin returns true when userRepository detects an ADMIN role")
    void testHasAnyAdminReturnsTrue() {
        when(userRepository.existsByRoleIgnoreCase("ADMIN")).thenReturn(true);
        assertTrue(adminProvisioningService.hasAnyAdmin());
    }

    @Test
    @DisplayName("hasAnyAdmin returns false when no ADMIN account exists")
    void testHasAnyAdminReturnsFalse() {
        when(userRepository.existsByRoleIgnoreCase("ADMIN")).thenReturn(false);
        assertFalse(adminProvisioningService.hasAnyAdmin());
    }

    @Test
    @DisplayName("provisionAdmin creates a new ADMIN user with encoded password when user does not exist")
    void testProvisionNewAdminUser() {
        when(userRepository.findByEmailIgnoreCase("admin@codeclimb.local")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("super_admin")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("SecureAdminPassword123!")).thenReturn("$2a$10$encodedHash123");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = adminProvisioningService.provisionAdmin(
                "CodeClimb Administrator",
                "admin@codeclimb.local",
                "super_admin",
                "SecureAdminPassword123!"
        );

        assertNotNull(result);
        assertEquals("CodeClimb Administrator", result.getFullName());
        assertEquals("admin@codeclimb.local", result.getEmail());
        assertEquals("super_admin", result.getUsername());
        assertEquals("ADMIN", result.getRole());
        assertEquals("$2a$10$encodedHash123", result.getPasswordHash());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("ADMIN", captor.getValue().getRole());
    }

    @Test
    @DisplayName("provisionAdmin promotes an existing student account to ADMIN role")
    void testPromoteExistingUserToAdmin() {
        User existingUser = new User();
        existingUser.setId(5L);
        existingUser.setFullName("Original Name");
        existingUser.setEmail("existing@codeclimb.local");
        existingUser.setUsername("existing_user");
        existingUser.setRole("STUDENT");

        when(userRepository.findByEmailIgnoreCase("existing@codeclimb.local")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.encode("NewAdminPassword123!")).thenReturn("$2a$10$newHash456");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = adminProvisioningService.provisionAdmin(
                "Updated Admin Name",
                "existing@codeclimb.local",
                "existing_user",
                "NewAdminPassword123!"
        );

        assertEquals("Updated Admin Name", result.getFullName());
        assertEquals("ADMIN", result.getRole());
        assertEquals("$2a$10$newHash456", result.getPasswordHash());
    }

    @Test
    @DisplayName("provisionAdmin throws ValidationException when password is shorter than 8 characters")
    void testShortPasswordThrowsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class, () ->
                adminProvisioningService.provisionAdmin(
                        "Admin Name",
                        "admin@codeclimb.local",
                        "admin_user",
                        "short"
                )
        );
        assertTrue(ex.getMessage().contains("at least 8 characters"));
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("provisionAdmin throws ValidationException when email is invalid")
    void testInvalidEmailThrowsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class, () ->
                adminProvisioningService.provisionAdmin(
                        "Admin Name",
                        "invalid-email-format",
                        "admin_user",
                        "ValidPassword123!"
                )
        );
        assertTrue(ex.getMessage().contains("valid email address"));
        verify(userRepository, never()).save(any());
    }
}

