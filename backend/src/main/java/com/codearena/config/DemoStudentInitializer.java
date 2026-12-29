package com.codearena.config;

import com.codearena.entity.User;
import com.codearena.repository.UserRepository;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * DemoStudentInitializer
 *
 * Optionally provisions a dedicated demo STUDENT account on startup when ALL three
 * environment variables are supplied:
 *   DEMO_STUDENT_USERNAME, DEMO_STUDENT_EMAIL, DEMO_STUDENT_PASSWORD
 *
 * Safety guarantees:
 * - Zero hardcoded credentials; skips silently when any variable is omitted.
 * - Strictly creates accounts with role STUDENT (never ADMIN).
 * - Never overwrites, modifies, or downgrades any existing user account.
 * - Never logs raw passwords.
 */
@Component
public class DemoStudentInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoStudentInitializer.class);

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}$"
    );
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoUsername;
    private final String demoEmail;
    private final String demoPassword;
    private final String demoFullName;

    public DemoStudentInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${codeclimb.demo.student.username:}") String demoUsername,
            @Value("${codeclimb.demo.student.email:}") String demoEmail,
            @Value("${codeclimb.demo.student.password:}") String demoPassword,
            @Value("${codeclimb.demo.student.full-name:CodeClimb Demo Student}") String demoFullName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoUsername = demoUsername;
        this.demoEmail = demoEmail;
        this.demoPassword = demoPassword;
        this.demoFullName = demoFullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (isBlank(demoUsername) || isBlank(demoEmail) || isBlank(demoPassword)) {
            return;
        }

        String trimmedUsername = demoUsername.trim();
        String trimmedEmail = demoEmail.trim().toLowerCase();
        String trimmedPassword = demoPassword.trim();
        String trimmedFullName = isBlank(demoFullName) ? "CodeClimb Demo Student" : demoFullName.trim();

        if (!USERNAME_PATTERN.matcher(trimmedUsername).matches()) {
            log.warn("Skipping demo student provisioning: username must be 3-20 alphanumeric/underscore characters.");
            return;
        }
        if (!EMAIL_PATTERN.matcher(trimmedEmail).matches()) {
            log.warn("Skipping demo student provisioning: DEMO_STUDENT_EMAIL is not a valid email address.");
            return;
        }
        if (trimmedPassword.length() < 8) {
            log.warn("Skipping demo student provisioning: DEMO_STUDENT_PASSWORD must be at least 8 characters.");
            return;
        }

        // Never overwrite or downgrade any existing account (student or admin).
        if (userRepository.existsByEmailIgnoreCase(trimmedEmail)
                || userRepository.existsByUsernameIgnoreCase(trimmedUsername)) {
            log.debug("Demo student account '{}' already exists. Skipping startup provisioning.", trimmedUsername);
            return;
        }

        User demoUser = new User();
        demoUser.setFullName(trimmedFullName);
        demoUser.setEmail(trimmedEmail);
        demoUser.setUsername(trimmedUsername);
        demoUser.setPasswordHash(passwordEncoder.encode(trimmedPassword));
        demoUser.setRole("STUDENT");
        userRepository.save(demoUser);
        log.info("Dedicated demo STUDENT account '{}' provisioned successfully.", trimmedUsername);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
