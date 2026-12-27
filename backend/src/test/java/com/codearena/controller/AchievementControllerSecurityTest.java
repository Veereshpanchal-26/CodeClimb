package com.codearena.controller;

import com.codearena.dto.AchievementDto;
import com.codearena.dto.AchievementSummaryResponse;
import com.codearena.dto.AchievementsResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.AchievementService;
import com.codearena.service.JwtService;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AchievementController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + AchievementControllerSecurityTest.TEST_JWT_SECRET)
class AchievementControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AchievementService achievementService;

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
    @DisplayName("All achievement endpoints reject unauthenticated callers with HTTP 401")
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/student/achievements")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/achievements/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/achievements/progress")).andExpect(status().isUnauthorized());
        verifyNoInteractions(achievementService);
    }

    @Test
    @DisplayName("All achievement endpoints forbid ADMIN role with HTTP 403")
    void adminRoleReturns403() throws Exception {
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/student/achievements")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/achievements/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/achievements/progress")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        verifyNoInteractions(achievementService);
    }

    @Test
    @DisplayName("Authenticated STUDENT receives achievements, summary, and progress scoped strictly to JWT identity")
    void studentGetsOwnAchievementsOnly() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        AchievementDto earned = new AchievementDto(
                "FIRST_SOLVE",
                "First Solve",
                "Solve your first coding problem.",
                "MILESTONES",
                "🎯",
                true,
                1,
                1,
                100,
                LocalDateTime.of(2026, 4, 1, 10, 0)
        );
        AchievementDto locked = new AchievementDto(
                "SOLVE_10",
                "10 Problems Solved",
                "Solve 10 unique coding problems.",
                "MILESTONES",
                "🚀",
                false,
                1,
                10,
                10,
                null
        );
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        byCategory.put("MILESTONES", 1);
        AchievementSummaryResponse summary = new AchievementSummaryResponse(17, 1, 16, 6, byCategory);
        AchievementsResponse full = new AchievementsResponse(summary, List.of(earned), List.of(locked), List.of(earned, locked));

        when(achievementService.getAchievements("alice_dev")).thenReturn(full);
        when(achievementService.getSummary("alice_dev")).thenReturn(summary);
        when(achievementService.getProgress("alice_dev")).thenReturn(List.of(earned, locked));

        // Even if caller passes a studentId query param, controller ignores it and uses JWT principal
        mockMvc.perform(get("/api/student/achievements?userId=999")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalBadges").value(17))
                .andExpect(jsonPath("$.summary.earnedBadges").value(1))
                .andExpect(jsonPath("$.earned[0].code").value("FIRST_SOLVE"))
                .andExpect(jsonPath("$.locked[0].code").value("SOLVE_10"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(get("/api/student/achievements/summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completionPercentage").value(6))
                .andExpect(jsonPath("$.earnedByCategory.MILESTONES").value(1));

        mockMvc.perform(get("/api/student/achievements/progress")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FIRST_SOLVE"))
                .andExpect(jsonPath("$[1].progressPercentage").value(10));

        verify(achievementService).getAchievements("alice_dev");
        verify(achievementService).getSummary("alice_dev");
        verify(achievementService).getProgress("alice_dev");
    }
}
