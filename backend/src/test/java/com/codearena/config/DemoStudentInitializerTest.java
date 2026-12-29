package com.codearena.config;

import com.codearena.entity.User;
import com.codearena.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoStudentInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Skips provisioning when demo environment variables are omitted")
    void skipsWhenEnvVarsMissing() {
        DemoStudentInitializer initializer = new DemoStudentInitializer(
                userRepository, passwordEncoder, "", "", "", "Demo Student"
        );
        initializer.run(new DefaultApplicationArguments());
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Skips provisioning when username or email already exists without modifying existing account")
    void skipsWhenAccountAlreadyExists() {
        when(userRepository.existsByEmailIgnoreCase("demo@example.com")).thenReturn(true);

        DemoStudentInitializer initializer = new DemoStudentInitializer(
                userRepository, passwordEncoder, "demo_student", "demo@example.com", "StrongDemoPass1!", "Demo Student"
        );
        initializer.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Rejects password shorter than 8 characters without saving")
    void rejectsWeakPassword() {
        DemoStudentInitializer initializer = new DemoStudentInitializer(
                userRepository, passwordEncoder, "demo_student", "demo@example.com", "short", "Demo Student"
        );
        initializer.run(new DefaultApplicationArguments());

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Provisions a STUDENT-only account with BCrypt-encoded password when absent and valid")
    void provisionsDemoStudentSafely() {
        when(userRepository.existsByEmailIgnoreCase("demo@example.com")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("demo_student")).thenReturn(false);
        when(passwordEncoder.encode("StrongDemoPass1!")).thenReturn("encoded-hash");

        DemoStudentInitializer initializer = new DemoStudentInitializer(
                userRepository, passwordEncoder, "demo_student", "DEMO@example.com", "StrongDemoPass1!", "CodeClimb Demo"
        );
        initializer.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("STUDENT", saved.getRole());
        assertEquals("demo_student", saved.getUsername());
        assertEquals("demo@example.com", saved.getEmail());
        assertEquals("CodeClimb Demo", saved.getFullName());
        assertEquals("encoded-hash", saved.getPasswordHash());
    }
}
