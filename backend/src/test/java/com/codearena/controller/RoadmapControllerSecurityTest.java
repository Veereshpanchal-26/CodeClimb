package com.codearena.controller;

import com.codearena.dto.RoadmapProgressSummaryResponse;
import com.codearena.dto.RoadmapResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.RoadmapStepNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.RoadmapService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoadmapController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + RoadmapControllerSecurityTest.TEST_JWT_SECRET)
class RoadmapControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private RoadmapService roadmapService;

    private User alice;
    private User admin;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice_dev");
        alice.setEmail("alice@example.com");
        alice.setFullName("Alice Smith");
        alice.setRole("STUDENT");

        admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setEmail("admin@example.com");
        admin.setFullName("Admin User");
        admin.setRole("ADMIN");
    }

    @Test
    @DisplayName("All roadmap endpoints reject unauthenticated callers with HTTP 401")
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/student/roadmap")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/roadmap/progress")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/student/roadmap/steps/1/complete")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/student/roadmap/steps/1/complete")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/student/roadmap/progress")).andExpect(status().isUnauthorized());
        verifyNoInteractions(roadmapService);
    }

    @Test
    @DisplayName("All roadmap endpoints forbid ADMIN role with HTTP 403")
    void adminRoleReturns403() throws Exception {
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/student/roadmap").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/roadmap/progress").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/student/roadmap/steps/1/complete").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/roadmap/steps/1/complete").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/roadmap/progress").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        verifyNoInteractions(roadmapService);
    }

    @Test
    @DisplayName("Authenticated STUDENT endpoints use only JWT identity and ignore query overrides")
    void studentEndpointsEnforceIdentityIsolation() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        RoadmapProgressSummaryResponse summary = new RoadmapProgressSummaryResponse(
                12, 1, 0, 11, 10, 8.3, List.of(1L), 2L
        );
        RoadmapResponse roadmap = new RoadmapResponse(summary, List.of());

        when(roadmapService.getRoadmap("alice_dev")).thenReturn(roadmap);
        when(roadmapService.getProgressSummary("alice_dev")).thenReturn(summary);
        when(roadmapService.markStepComplete("alice_dev", 1L)).thenReturn(roadmap);
        when(roadmapService.markStepIncomplete("alice_dev", 1L)).thenReturn(roadmap);
        when(roadmapService.resetProgress("alice_dev")).thenReturn(roadmap);

        mockMvc.perform(get("/api/student/roadmap?studentId=999&username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalSteps").value(12))
                .andExpect(jsonPath("$.summary.completedSteps").value(1))
                .andExpect(jsonPath("$.summary.completionPercentage").value(8.3));

        mockMvc.perform(get("/api/student/roadmap/progress")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingSteps").value(11))
                .andExpect(jsonPath("$.nextRecommendedStepId").value(2));

        mockMvc.perform(post("/api/student/roadmap/steps/1/complete")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.completedSteps").value(1));

        mockMvc.perform(delete("/api/student/roadmap/steps/1/complete")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/student/roadmap/progress")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        verify(roadmapService).getRoadmap("alice_dev");
        verify(roadmapService).getProgressSummary("alice_dev");
        verify(roadmapService).markStepComplete("alice_dev", 1L);
        verify(roadmapService).markStepIncomplete("alice_dev", 1L);
        verify(roadmapService).resetProgress("alice_dev");
        verify(roadmapService, never()).getRoadmap("bob_dev");
    }

    @Test
    @DisplayName("Returns 404 for nonexistent step and 400 for malformed step ID")
    void returns404And400OnInvalidStepIds() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        when(roadmapService.markStepComplete("alice_dev", 999L))
                .thenThrow(new RoadmapStepNotFoundException(999L));

        mockMvc.perform(post("/api/student/roadmap/steps/999/complete")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post("/api/student/roadmap/steps/abc/complete")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Roadmap step ID must be a positive integer."));
    }
}
