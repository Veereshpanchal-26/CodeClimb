package com.codearena.controller;

import com.codearena.dto.LeaderboardEntryDto;
import com.codearena.dto.LeaderboardMyRankResponse;
import com.codearena.dto.LeaderboardResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.LeaderboardService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeaderboardController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + LeaderboardControllerSecurityTest.TEST_JWT_SECRET)
class LeaderboardControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private LeaderboardService leaderboardService;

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
    @DisplayName("Leaderboard endpoints return 401 when unauthenticated and 403 for ADMIN")
    void authAndRoleEnforcement() throws Exception {
        mockMvc.perform(get("/api/student/leaderboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/leaderboard/me")).andExpect(status().isUnauthorized());

        String adminToken = jwtService.generateToken(admin);
        mockMvc.perform(get("/api/student/leaderboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/leaderboard/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        verifyNoInteractions(leaderboardService);
    }

    @Test
    @DisplayName("Returns public-safe leaderboard and ignores client identity query overrides")
    void studentLeaderboardPrivacyAndIdentityIsolation() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        LeaderboardEntryDto e1 = new LeaderboardEntryDto(1, "Bob Jones", "BJ", false, 8, 5, 2, 1, false);
        LeaderboardEntryDto e2 = new LeaderboardEntryDto(2, "Alice Smith", "AS", true, 6, 4, 2, 0, true);
        LeaderboardResponse response = new LeaderboardResponse(
                List.of(e1, e2), List.of(e1, e2), e2, 0, 20, 2, 1, false, false
        );

        when(leaderboardService.getLeaderboard("alice_dev", 0, 20)).thenReturn(response);
        when(leaderboardService.getMyRank("alice_dev")).thenReturn(new LeaderboardMyRankResponse(e2, 2));

        mockMvc.perform(get("/api/student/leaderboard?page=0&size=20&userId=2&username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(2))
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[0].displayName").value("Bob Jones"))
                .andExpect(jsonPath("$.entries[0].email").doesNotExist())
                .andExpect(jsonPath("$.entries[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.entries[0].profilePhotoPath").doesNotExist())
                .andExpect(jsonPath("$.entries[0].username").doesNotExist())
                .andExpect(jsonPath("$.currentStudent.rank").value(2))
                .andExpect(jsonPath("$.currentStudent.currentUser").value(true));

        mockMvc.perform(get("/api/student/leaderboard/me")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entry.rank").value(2))
                .andExpect(jsonPath("$.totalStudents").value(2));

        verify(leaderboardService).getLeaderboard("alice_dev", 0, 20);
        verify(leaderboardService).getMyRank("alice_dev");
        verify(leaderboardService, never()).getLeaderboard(eq("bob_dev"), anyInt(), anyInt());
    }

    @Test
    @DisplayName("Returns 400 on malformed pagination parameters")
    void malformedPaginationReturns400() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        mockMvc.perform(get("/api/student/leaderboard?page=abc&size=20")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pagination parameters must be valid integers."));
    }
}
