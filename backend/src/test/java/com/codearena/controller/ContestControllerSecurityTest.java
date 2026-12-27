package com.codearena.controller;

import com.codearena.dto.ContestDetailDto;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestRegistrationsResponse;
import com.codearena.dto.ContestSummaryDto;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.ContestService;
import com.codearena.service.JwtService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AdminContestController.class, StudentContestController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + ContestControllerSecurityTest.TEST_JWT_SECRET)
class ContestControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ContestService contestService;

    private User alice;
    private User admin;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(2L);
        alice.setUsername("alice_dev");
        alice.setEmail("alice@example.com");
        alice.setFullName("Alice Smith");
        alice.setRole("STUDENT");

        admin = new User();
        admin.setId(1L);
        admin.setUsername("admin_user");
        admin.setEmail("admin@example.com");
        admin.setFullName("Admin User");
        admin.setRole("ADMIN");
    }

    @Test
    @DisplayName("Unauthenticated requests to admin and student contest endpoints return HTTP 401")
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/admin/contests")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/contests")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/contests")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/student/contests/1/register")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/student/contests/1/submit")).andExpect(status().isUnauthorized());
        verifyNoInteractions(contestService);
    }

    @Test
    @DisplayName("STUDENT role is forbidden from admin contest endpoints and ADMIN role is forbidden from student contest endpoints")
    void roleSeparationEnforced() throws Exception {
        String studentToken = jwtService.generateToken(alice);
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/admin/contests").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/contests/1/publish").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/contests/1/registrations").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/student/contests").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/student/contests/1/register").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/contests/1/register").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        verifyNoInteractions(contestService);
    }

    @Test
    @DisplayName("ADMIN can list contests, create drafts, view registrations, and leaderboard")
    void adminEndpointsWorkForAdmin() throws Exception {
        String adminToken = jwtService.generateToken(admin);
        Instant now = Instant.parse("2026-12-28T12:00:00Z");

        when(contestService.listAdminContests("admin_user")).thenReturn(List.of(
                new ContestSummaryDto(1L, "Weekly #1", "Desc", now, now.plusSeconds(7200), 120,
                        "POINTS", 10, "DRAFT", "DRAFT", 2, 0, 0, false, null, null, null, now)
        ));
        when(contestService.getAdminRegistrations(1L, "admin_user")).thenReturn(
                new ContestRegistrationsResponse(1L, "Weekly #1", 0, 0, 0, List.of())
        );
        when(contestService.getAdminLeaderboard(1L, "admin_user")).thenReturn(
                new ContestLeaderboardResponse(1L, "Weekly #1", "DRAFT", "POINTS", 10, 2, 0, now, List.of())
        );
        when(contestService.createContest(any(), eq("admin_user"))).thenReturn(
                new ContestDetailDto(1L, "Weekly #1", "Desc", null, now, now.plusSeconds(7200), 120,
                        "POINTS", 10, "DRAFT", "DRAFT", 1, 0, 0, false, true, false, null, null, null, now, List.of())
        );

        mockMvc.perform(get("/api/admin/contests").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("DRAFT"));

        mockMvc.perform(post("/api/admin/contests")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Weekly #1",
                                  "description": "Practice contest",
                                  "startTime": "2026-12-29T10:00:00Z",
                                  "endTime": "2026-12-29T12:00:00Z",
                                  "durationMinutes": 120,
                                  "scoringMode": "POINTS",
                                  "penaltyMinutes": 10,
                                  "problems": [{"problemId": 1, "sortOrder": 1, "points": 100}]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(get("/api/admin/contests/1/registrations").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistrations").value(0));

        mockMvc.perform(get("/api/admin/contests/1/leaderboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalParticipants").value(0));
    }

    @Test
    @DisplayName("PUT /api/admin/contests/{id} enforces ADMIN role, validates body, and updates draft contest")
    void adminEditEndpointSecurityAndValidation() throws Exception {
        String adminToken = jwtService.generateToken(admin);
        String studentToken = jwtService.generateToken(alice);
        Instant now = Instant.parse("2026-12-28T12:00:00Z");

        String validBody = """
                {
                  "title": "Edited Contest",
                  "description": "Updated desc",
                  "rules": "Updated rules",
                  "startTime": "2026-12-29T10:00:00Z",
                  "endTime": "2026-12-29T11:30:00Z",
                  "durationMinutes": 90,
                  "scoringMode": "POINTS",
                  "penaltyMinutes": 10,
                  "problems": [{"problemId": 1, "sortOrder": 1, "points": 100}]
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(put("/api/admin/contests/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isUnauthorized());

        // Student -> 403
        mockMvc.perform(put("/api/admin/contests/1")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden());

        // Invalid payload -> 400
        mockMvc.perform(put("/api/admin/contests/1")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"\",\"problems\":[]}"))
                .andExpect(status().isBadRequest());

        // Valid admin edit -> 200
        when(contestService.updateContest(eq(1L), any(), eq("admin_user"))).thenReturn(
                new ContestDetailDto(1L, "Edited Contest", "Updated desc", "Updated rules",
                        now, now.plusSeconds(5400), 90, "POINTS", 10, "DRAFT", "DRAFT",
                        1, 0, 0, false, true, false, null, null, null, now, List.of())
        );

        mockMvc.perform(put("/api/admin/contests/1")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited Contest"))
                .andExpect(jsonPath("$.rules").value("Updated rules"));
    }

    @Test
    @DisplayName("STUDENT can list contests and fetch leaderboard using JWT identity only")
    void studentEndpointsWorkForStudent() throws Exception {
        String studentToken = jwtService.generateToken(alice);
        Instant now = Instant.parse("2026-12-28T12:00:00Z");

        when(contestService.listStudentContests("alice_dev")).thenReturn(List.of(
                new ContestSummaryDto(2L, "Weekly #2", "Desc", now, now.plusSeconds(7200), 120,
                        "POINTS", 10, "PUBLISHED", "ONGOING", 2, 10, 5, true, 100, 1, 1, now)
        ));
        when(contestService.getStudentLeaderboard(2L, "alice_dev")).thenReturn(
                new ContestLeaderboardResponse(2L, "Weekly #2", "ONGOING", "POINTS", 10, 2, 1, now, List.of())
        );

        mockMvc.perform(get("/api/student/contests").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ONGOING"))
                .andExpect(jsonPath("$[0].registered").value(true));

        mockMvc.perform(get("/api/student/contests/2/leaderboard").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ONGOING"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }
}
