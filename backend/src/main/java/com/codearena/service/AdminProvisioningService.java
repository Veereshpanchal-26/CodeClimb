package com.codearena.service;

import com.codearena.entity.User;
import com.codearena.exception.ValidationException;
import com.codearena.repository.UserRepository;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AdminProvisioningService
 * 
 * Safely provisions and manages administrative accounts for CodeClimb.
 * Enforces strict role isolation:
 * - Public registration strictly provisions the STUDENT role.
 * - Administrator provisioning is controlled via this isolated service.
 * - Credentials and raw passwords are never logged, exposed, or stored in plaintext.
 */
@Service
public class AdminProvisioningService {

    private static final Logger log = LoggerFactory.getLogger(AdminProvisioningService.class);

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}$"
    );
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminProvisioningService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Checks whether any administrator account currently exists in the platform.
     * 
     * @return true if an admin user already exists, false otherwise
     */
    public boolean hasAnyAdmin() {
        return userRepository.existsByRoleIgnoreCase("ADMIN");
    }

    /**
     * Provisions the initial administrator account safely.
     * 
     * If an existing user matches the provided email or username, that user is promoted
     * to the ADMIN role and their password hash is updated.
     * If no existing user matches, a new user account with role ADMIN is created.
     * 
     * @param fullName Full name of the administrator
     * @param email Email address for the administrator
     * @param username Username for the administrator
     * @param rawPassword Secure password provided via environment variable
     * @return The provisioned or promoted User entity
     * @throws ValidationException if any input fails format or length criteria
     */
    @Transactional
    public User provisionAdmin(String fullName, String email, String username, String rawPassword) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new ValidationException("Administrator full name cannot be empty.");
        }
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new ValidationException("A valid email address is required for administrator provisioning.");
        }
        if (username == null || !USERNAME_PATTERN.matcher(username.trim()).matches()) {
            throw new ValidationException("Administrator username must be 3-20 characters (alphanumeric and underscores).");
        }
        if (rawPassword == null || rawPassword.trim().length() < 8) {
            throw new ValidationException("Administrator password must be at least 8 characters.");
        }

        String trimmedEmail = email.trim().toLowerCase();
        String trimmedUsername = username.trim();
        String trimmedFullName = fullName.trim();

        // Check if an existing account matches either the email or username
        Optional<User> existingUser = userRepository.findByEmailIgnoreCase(trimmedEmail);
        if (existingUser.isEmpty()) {
            existingUser = userRepository.findByUsernameIgnoreCase(trimmedUsername);
        }

        User user;
        if (existingUser.isPresent()) {
            user = existingUser.get();
            user.setFullName(trimmedFullName);
            user.setRole("ADMIN");
            user.setPasswordHash(passwordEncoder.encode(rawPassword.trim()));
            log.info("Existing account '{}' has been updated with the ADMIN role.", user.getUsername());
        } else {
            user = new User();
            user.setFullName(trimmedFullName);
            user.setEmail(trimmedEmail);
            user.setUsername(trimmedUsername);
            user.setPasswordHash(passwordEncoder.encode(rawPassword.trim()));
            user.setRole("ADMIN");
            log.info("Initial administrator account '{}' provisioned successfully.", user.getUsername());
        }

        return userRepository.save(user);
    }
}

