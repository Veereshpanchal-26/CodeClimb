package com.codearena.config;

import com.codearena.service.AdminProvisioningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * AdminUserInitializer
 * 
 * Automatically checks on application startup whether an administrator exists.
 * If no administrator account exists AND initialization credentials are provided
 * via environment variables (ADMIN_INITIAL_USERNAME, ADMIN_INITIAL_EMAIL, ADMIN_INITIAL_PASSWORD),
 * this runner provisions the initial administrator account.
 * 
 * If credentials are not provided or an admin already exists, it skips provisioning.
 * Passwords and sensitive tokens are NEVER hardcoded or logged.
 */
@Component
public class AdminUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserInitializer.class);

    private final AdminProvisioningService adminProvisioningService;
    private final String initialUsername;
    private final String initialEmail;
    private final String initialPassword;
    private final String initialFullName;

    public AdminUserInitializer(
            AdminProvisioningService adminProvisioningService,
            @Value("${codeclimb.admin.initial.username:}") String initialUsername,
            @Value("${codeclimb.admin.initial.email:}") String initialEmail,
            @Value("${codeclimb.admin.initial.password:}") String initialPassword,
            @Value("${codeclimb.admin.initial.full-name:CodeClimb Administrator}") String initialFullName
    ) {
        this.adminProvisioningService = adminProvisioningService;
        this.initialUsername = initialUsername;
        this.initialEmail = initialEmail;
        this.initialPassword = initialPassword;
        this.initialFullName = initialFullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminProvisioningService.hasAnyAdmin()) {
            log.debug("At least one administrator account already exists. Skipping startup admin provisioning.");
            return;
        }

        if (initialUsername == null || initialUsername.isBlank() ||
            initialEmail == null || initialEmail.isBlank() ||
            initialPassword == null || initialPassword.isBlank()) {
            log.info("No administrator account detected. To provision the initial administrator, " +
                     "set ADMIN_INITIAL_USERNAME, ADMIN_INITIAL_EMAIL, and ADMIN_INITIAL_PASSWORD environment variables.");
            return;
        }

        try {
            adminProvisioningService.provisionAdmin(
                    initialFullName,
                    initialEmail,
                    initialUsername,
                    initialPassword
            );
            log.info("Initial administrator account '{}' provisioned successfully on startup.", initialUsername.trim());
        } catch (Exception e) {
            log.error("Failed to provision initial administrator account on startup: {}", e.getMessage());
        }
    }
}

