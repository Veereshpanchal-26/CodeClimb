package com.codearena.service;

import com.codearena.dto.LoginRequest;
import com.codearena.dto.LoginResponse;
import com.codearena.dto.RegisterRequest;
import com.codearena.dto.UserResponse;
import com.codearena.entity.User;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.UserRepository;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AuthService
 * 
 * Business logic layer for student registration and authentication.
 * Enforces validation, duplicate checks, cryptographic password hashing,
 * and secure JWT token generation.
 */
@Service
public class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 8;

    // Regex for standard email format validation
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}$"
    );

    // Regex for username: 3-20 characters, alphanumeric and underscores only
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * Constructor Injection: Spring automatically injects UserRepository, PasswordEncoder, and JwtService.
     */
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Registers a new student account.
     * 
     * @param request Student registration details (name, email, username, password, confirmPassword)
     * @return UserResponse containing safe account details without exposing password hashes
     * @throws ValidationException if any input fails format or completeness rules
     * @throws DuplicateResourceException if the email or username is already registered
     */
    @Transactional
    public UserResponse registerStudent(RegisterRequest request) {
        // 1. Verify request payload exists
        if (request == null) {
            throw new ValidationException("Registration request cannot be empty.");
        }

        // 2. Validate input fields
        validateRegistrationFields(request);

        String trimmedEmail = request.getEmail().trim().toLowerCase();
        String trimmedUsername = request.getUsername().trim();
        String trimmedFullName = request.getFullName().trim();

        // 3. Check for existing duplicate email
        if (userRepository.existsByEmailIgnoreCase(trimmedEmail)) {
            throw new DuplicateResourceException("An account with this email address already exists.");
        }

        // 4. Check for existing duplicate username
        if (userRepository.existsByUsernameIgnoreCase(trimmedUsername)) {
            throw new DuplicateResourceException("Username '" + trimmedUsername + "' is already taken.");
        }

        // 5. Hash the password using BCrypt before persisting
        String hashedPassword = passwordEncoder.encode(request.getPassword());

        // 6. Build the User entity with role STUDENT
        User user = new User();
        user.setFullName(trimmedFullName);
        user.setEmail(trimmedEmail);
        user.setUsername(trimmedUsername);
        user.setPasswordHash(hashedPassword);
        user.setRole("STUDENT");

        // 7. Save user to MySQL via repository
        User savedUser = userRepository.save(user);

        // 8. Return safe response DTO (passwordHash is never exposed)
        return UserResponse.fromEntity(savedUser, "Student registered successfully.");
    }

    /**
     * Authenticates a student using their email or username and password.
     * 
     * @param request Login credentials (emailOrUsername, password)
     * @return LoginResponse containing signed JWT token, expiration, and safe UserResponse
     * @throws ValidationException if email/username or password is missing or blank
     * @throws InvalidCredentialsException if credentials are invalid (user not found or password incorrect)
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // 1. Verify request payload exists
        if (request == null) {
            throw new ValidationException("Login request cannot be empty.");
        }

        // 2. Validate required fields
        if (request.getEmailOrUsername() == null || request.getEmailOrUsername().trim().isEmpty()) {
            throw new ValidationException("Email or username is required.");
        }
        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            throw new ValidationException("Password is required.");
        }

        String identifier = request.getEmailOrUsername().trim();

        // 3. Find user by email or username (case-insensitive)
        Optional<User> userOptional = userRepository.findByEmailIgnoreCase(identifier);
        if (userOptional.isEmpty()) {
            userOptional = userRepository.findByUsernameIgnoreCase(identifier);
        }

        // 4. If user does not exist, reject with a safe generic error message
        if (userOptional.isEmpty()) {
            throw new InvalidCredentialsException("Invalid email/username or password.");
        }

        User user = userOptional.get();

        // 5. Verify submitted password against stored BCrypt hash
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email/username or password.");
        }

        // 6. Generate signed JWT token
        String token = jwtService.generateToken(user);

        // 7. Return safe LoginResponse (expiresIn in seconds)
        UserResponse userResponse = UserResponse.fromEntity(user, "User authenticated successfully.");
        long expiresInSeconds = jwtService.getExpirationMs() / 1000;

        return new LoginResponse(
                token,
                "Bearer",
                expiresInSeconds,
                userResponse,
                "Login successful."
        );
    }

    /**
     * Helper method to validate registration input formats and constraints.
     */
    private void validateRegistrationFields(RegisterRequest request) {
        // Full Name
        if (request.getFullName() == null || request.getFullName().trim().isEmpty()) {
            throw new ValidationException("Full name is required.");
        }
        if (request.getFullName().trim().length() < 2) {
            throw new ValidationException("Full name must be at least 2 characters long.");
        }

        // Email
        if (request.getEmail() == null || request.getEmail().trim().isEmpty()) {
            throw new ValidationException("Email address is required.");
        }
        if (!EMAIL_PATTERN.matcher(request.getEmail().trim()).matches()) {
            throw new ValidationException("Invalid email format (e.g., student@example.com).");
        }

        // Username
        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            throw new ValidationException("Username is required.");
        }
        if (!USERNAME_PATTERN.matcher(request.getUsername().trim()).matches()) {
            throw new ValidationException("Username must be 3–20 characters long and contain only letters, numbers, and underscores.");
        }

        // Password
        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            throw new ValidationException("Password is required.");
        }
        if (request.getPassword().length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }

        // Confirm Password Match
        if (request.getConfirmPassword() == null || request.getConfirmPassword().isEmpty()) {
            throw new ValidationException("Confirmation password is required.");
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new ValidationException("Passwords do not match.");
        }
    }
}

