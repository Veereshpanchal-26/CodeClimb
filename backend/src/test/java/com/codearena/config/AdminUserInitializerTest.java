package com.codearena.config;

import com.codearena.entity.User;
import com.codearena.service.AdminProvisioningService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserInitializerTest {

    @Mock
    private AdminProvisioningService adminProvisioningService;

    @Test
    @DisplayName("Initializer skips provisioning when an admin user already exists in DB")
    void skipsWhenAdminAlreadyExists() {
        when(adminProvisioningService.hasAnyAdmin()).thenReturn(true);

        AdminUserInitializer initializer = new AdminUserInitializer(
                adminProvisioningService,
                "super_admin",
                "admin@codeclimb.local",
                "Password123!",
                "CodeClimb Admin"
        );

        initializer.run(new DefaultApplicationArguments(new String[0]));

        verify(adminProvisioningService, never()).provisionAdmin(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Initializer skips provisioning when environment credentials are blank")
    void skipsWhenCredentialsAreBlank() {
        when(adminProvisioningService.hasAnyAdmin()).thenReturn(false);

        AdminUserInitializer initializer = new AdminUserInitializer(
                adminProvisioningService,
                "",
                "",
                "",
                "CodeClimb Admin"
        );

        initializer.run(new DefaultApplicationArguments(new String[0]));

        verify(adminProvisioningService, never()).provisionAdmin(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Initializer provisions admin when no admin exists and valid env credentials are provided")
    void provisionsAdminWhenConfigured() {
        when(adminProvisioningService.hasAnyAdmin()).thenReturn(false);
        when(adminProvisioningService.provisionAdmin(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new User());

        AdminUserInitializer initializer = new AdminUserInitializer(
                adminProvisioningService,
                "super_admin",
                "admin@codeclimb.local",
                "Password123!",
                "CodeClimb Administrator"
        );

        initializer.run(new DefaultApplicationArguments(new String[0]));

        verify(adminProvisioningService).provisionAdmin(
                "CodeClimb Administrator",
                "admin@codeclimb.local",
                "super_admin",
                "Password123!"
        );
    }
}

