package com.codearena.controller;

import com.codearena.dto.ActivityCalendarResponse;
import com.codearena.dto.ActivityDayDto;
import com.codearena.dto.ChangePasswordRequest;
import com.codearena.dto.DifficultyStatsDto;
import com.codearena.dto.RecentSubmissionDto;
import com.codearena.dto.StudentDashboardStatsResponse;
import com.codearena.dto.TopicStatsDto;
import com.codearena.dto.UpdateProfileRequest;
import com.codearena.dto.UserResponse;
import com.codearena.entity.User;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProfilePhotoNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.ProfilePhotoStorageService;
import com.codearena.service.StudentService;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.IMAGE_PNG;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * StudentController Security Integration Tests
 * 
 * Exercises the realistic Spring Security filter chain with real JWT cryptographic tokens:
 * - Verifies unauthenticated, malformed, and expired tokens are rejected with HTTP 401.
 * - Verifies valid JWT tokens authenticate the caller and return the caller's profile.
 * - Verifies user isolation (a student cannot access another student's profile).
 */
@WebMvcTest(StudentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + StudentControllerSecurityTest.TEST_JWT_SECRET)
class StudentControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private StudentService studentService;

    private User alice;
    private User bob;
    private UserResponse aliceResponse;
    private UserResponse bobResponse;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setFullName("Alice Smith");
        alice.setEmail("alice@example.com");
        alice.setUsername("alice_dev");
        alice.setPasswordHash("$2a$10$hashedPwAlice123");
        alice.setRole("STUDENT");
        alice.setCreatedAt(LocalDateTime.now());

        bob = new User();
        bob.setId(2L);
        bob.setFullName("Bob Jones");
        bob.setEmail("bob@example.com");
        bob.setUsername("bob_dev");
        bob.setPasswordHash("$2a$10$hashedPwBob456");
        bob.setRole("STUDENT");
        bob.setCreatedAt(LocalDateTime.now());

        aliceResponse = new UserResponse(
                1L,
                "Alice Smith",
                "alice@example.com",
                "alice_dev",
                "STUDENT",
                LocalDateTime.now(),
                "Student profile retrieved successfully."
        );

        bobResponse = new UserResponse(
                2L,
                "Bob Jones",
                "bob@example.com",
                "bob_dev",
                "STUDENT",
                LocalDateTime.now(),
                "Student profile retrieved successfully."
        );
    }

    @Test
    @DisplayName("GET /api/student/me without JWT token returns HTTP 401 Unauthorized")
    void testNoJwtReturns401() throws Exception {
        mockMvc.perform(get("/api/student/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication required. Please provide a valid Bearer token."))
                .andExpect(jsonPath("$.path").value("/api/student/me"));
    }

    @Test
    @DisplayName("GET /api/student/me with invalid/tampered JWT returns HTTP 401 Unauthorized")
    void testInvalidJwtReturns401() throws Exception {
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.invalidPayload.tamperedSignature"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("GET /api/student/me with expired JWT returns HTTP 401 Unauthorized")
    void testExpiredJwtReturns401() throws Exception {
        // Create a JWT service instance configured with a negative lifespan (already expired)
        JwtService expiredJwtService = new JwtService(TEST_JWT_SECRET, -5000L);
        String expiredToken = expiredJwtService.generateToken(alice);

        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("GET /api/student/me with valid JWT returns HTTP 200 and the student's profile without passwords")
    void testValidJwtReturns200AndProfile() throws Exception {
        String validToken = jwtService.generateToken(alice);
        when(studentService.getProfile("alice_dev")).thenReturn(aliceResponse);

        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("A student cannot access another student's private profile by passing query parameters or headers")
    void testStudentCannotAccessAnotherStudentsProfile() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        String bobToken = jwtService.generateToken(bob);

        when(studentService.getProfile("alice_dev")).thenReturn(aliceResponse);
        when(studentService.getProfile("bob_dev")).thenReturn(bobResponse);

        // 1. Alice queries /api/student/me -> gets Alice's profile
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"));

        // 2. Alice tries to tamper request with query parameters targeting Bob -> STILL receives Alice's profile
        mockMvc.perform(get("/api/student/me?username=bob_dev&id=2")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"));

        // 3. Bob queries /api/student/me with Bob's token -> gets Bob's profile
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.username").value("bob_dev"))
                .andExpect(jsonPath("$.fullName").value("Bob Jones"));
    }

    @Test
    @DisplayName("Profile photo endpoints require an authenticated student")
    void profilePhotoEndpointsRequireAuthentication() throws Exception {
        MockMultipartFile photo = new MockMultipartFile("file", "photo.png", "image/png", new byte[] {1, 2, 3});

        mockMvc.perform(get("/api/student/me/photo"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/student/me/photo").file(photo))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/student/me/photo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Non-student authenticated users cannot manage profile photos")
    void profilePhotoEndpointsRequireStudentRole() throws Exception {
        User admin = new User();
        admin.setId(3L);
        admin.setFullName("Admin User");
        admin.setEmail("admin@example.com");
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);
        MockMultipartFile photo = new MockMultipartFile("file", "photo.png", "image/png", new byte[] {1, 2, 3});

        mockMvc.perform(get("/api/student/me/photo")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/student/me/photo")
                        .file(photo)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/me/photo")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Photo upload and removal use only the authenticated student's identity")
    void photoChangesUseAuthenticatedStudentIdentity() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        MockMultipartFile photo = new MockMultipartFile(
                "file", "photo.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}
        );
        aliceResponse.setProfilePhotoUrl("/api/student/me/photo");
        when(studentService.updateProfilePhoto(eq("alice_dev"), any())).thenReturn(aliceResponse);
        when(studentService.removeProfilePhoto("alice_dev")).thenReturn(aliceResponse);

        mockMvc.perform(multipart("/api/student/me/photo")
                        .file(photo)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.profilePhotoUrl").value("/api/student/me/photo"));

        mockMvc.perform(delete("/api/student/me/photo")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice_dev"));

        verify(studentService).updateProfilePhoto(eq("alice_dev"), any());
        verify(studentService).removeProfilePhoto("alice_dev");
    }

    @Test
    @DisplayName("Authenticated profile photo is served only for the current student")
    void profilePhotoReadUsesAuthenticatedStudentIdentity() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        byte[] image = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        when(studentService.getProfilePhoto("alice_dev")).thenReturn(
                Optional.of(new ProfilePhotoStorageService.StoredPhoto(image, IMAGE_PNG))
        );

        mockMvc.perform(get("/api/student/me/photo")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(IMAGE_PNG))
                .andExpect(content().bytes(image));

        verify(studentService).getProfilePhoto("alice_dev");
    }

    // ==========================================
    // Phase B.3 Dashboard Statistics API Tests
    // ==========================================

    @Test
    @DisplayName("GET /api/student/dashboard-stats without JWT token returns HTTP 401 Unauthorized")
    void testDashboardStatsWithoutJwtReturns401() throws Exception {
        mockMvc.perform(get("/api/student/dashboard-stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication required. Please provide a valid Bearer token."))
                .andExpect(jsonPath("$.path").value("/api/student/dashboard-stats"));
    }

    @Test
    @DisplayName("GET /api/student/dashboard-stats with invalid or expired JWT returns HTTP 401 Unauthorized")
    void testDashboardStatsWithInvalidOrExpiredJwtReturns401() throws Exception {
        // Tampered token
        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.invalidPayload.tamperedSignature"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // Expired token
        JwtService expiredJwtService = new JwtService(TEST_JWT_SECRET, -5000L);
        String expiredToken = expiredJwtService.generateToken(alice);

        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("GET /api/student/dashboard-stats with valid JWT returns HTTP 200 and all dashboard metrics")
    void testDashboardStatsWithValidJwtReturns200() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        DifficultyStatsDto aliceDiff = new DifficultyStatsDto(2, 5, 1, 3, 0, 2);
        RecentSubmissionDto rec1 = new RecentSubmissionDto(
                101L, 1L, "Two Sum", "EASY", "JAVA", "ACCEPTED", 35L, 12000L, LocalDateTime.now()
        );
        StudentDashboardStatsResponse aliceStats = new StudentDashboardStatsResponse(
                10L, 3L, 8L, 5L, 2L, 1L, 62.5, 3, aliceDiff, List.of(rec1)
        );

        when(studentService.getDashboardStatistics("alice_dev")).thenReturn(aliceStats);

        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProblems").value(10))
                .andExpect(jsonPath("$.distinctProblemsSolved").value(3))
                .andExpect(jsonPath("$.totalSubmissions").value(8))
                .andExpect(jsonPath("$.acceptedSubmissions").value(5))
                .andExpect(jsonPath("$.wrongAnswerSubmissions").value(2))
                .andExpect(jsonPath("$.otherErrorSubmissions").value(1))
                .andExpect(jsonPath("$.successRate").value(62.5))
                .andExpect(jsonPath("$.currentStreakDays").value(3))
                .andExpect(jsonPath("$.difficulty.easySolved").value(2))
                .andExpect(jsonPath("$.difficulty.totalEasy").value(5))
                .andExpect(jsonPath("$.difficulty.mediumSolved").value(1))
                .andExpect(jsonPath("$.difficulty.totalMedium").value(3))
                .andExpect(jsonPath("$.difficulty.hardSolved").value(0))
                .andExpect(jsonPath("$.difficulty.totalHard").value(2))
                .andExpect(jsonPath("$.recentSubmissions[0].id").value(101))
                .andExpect(jsonPath("$.recentSubmissions[0].problemTitle").value("Two Sum"))
                .andExpect(jsonPath("$.recentSubmissions[0].difficulty").value("EASY"))
                .andExpect(jsonPath("$.recentSubmissions[0].status").value("ACCEPTED"));

        verify(studentService).getDashboardStatistics("alice_dev");
    }

    @Test
    @DisplayName("Student A cannot access Student B's statistics (strict identity isolation)")
    void testDashboardStatsStudentIsolation() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        String bobToken = jwtService.generateToken(bob);

        StudentDashboardStatsResponse aliceStats = new StudentDashboardStatsResponse(
                10L, 3L, 8L, 5L, 2L, 1L, 62.5, 3,
                new DifficultyStatsDto(2, 5, 1, 3, 0, 2), Collections.emptyList()
        );
        StudentDashboardStatsResponse bobStats = new StudentDashboardStatsResponse(
                10L, 1L, 2L, 1L, 1L, 0L, 50.0, 1,
                new DifficultyStatsDto(1, 5, 0, 3, 0, 2), Collections.emptyList()
        );

        when(studentService.getDashboardStatistics("alice_dev")).thenReturn(aliceStats);
        when(studentService.getDashboardStatistics("bob_dev")).thenReturn(bobStats);

        // 1. Alice gets Alice's statistics
        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctProblemsSolved").value(3))
                .andExpect(jsonPath("$.successRate").value(62.5));

        // 2. Bob gets Bob's statistics
        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctProblemsSolved").value(1))
                .andExpect(jsonPath("$.successRate").value(50.0));

        verify(studentService).getDashboardStatistics("alice_dev");
        verify(studentService).getDashboardStatistics("bob_dev");
    }

    @Test
    @DisplayName("Endpoint does not accept userId or username overrides from query parameters")
    void testDashboardStatsIgnoresQueryParameterOverrides() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        StudentDashboardStatsResponse aliceStats = new StudentDashboardStatsResponse(
                10L, 3L, 8L, 5L, 2L, 1L, 62.5, 3,
                new DifficultyStatsDto(2, 5, 1, 3, 0, 2), Collections.emptyList()
        );
        when(studentService.getDashboardStatistics("alice_dev")).thenReturn(aliceStats);

        // Alice attempts to pass ?userId=2&username=bob_dev to impersonate Bob
        mockMvc.perform(get("/api/student/dashboard-stats?userId=2&username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctProblemsSolved").value(3))
                .andExpect(jsonPath("$.successRate").value(62.5));

        // Confirms service was strictly called with authenticated principal "alice_dev", never "bob_dev"
        verify(studentService).getDashboardStatistics("alice_dev");
        verify(studentService, org.mockito.Mockito.never()).getDashboardStatistics("bob_dev");
    }

    @Test
    @DisplayName("Empty statistics return successfully with HTTP 200 for student with no submissions")
    void testDashboardStatsEmptyReturns200() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        StudentDashboardStatsResponse emptyStats = new StudentDashboardStatsResponse(
                5L, 0L, 0L, 0L, 0L, 0L, 0.0, 0,
                new DifficultyStatsDto(0, 2, 0, 2, 0, 1), Collections.emptyList()
        );
        when(studentService.getDashboardStatistics("alice_dev")).thenReturn(emptyStats);

        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProblems").value(5))
                .andExpect(jsonPath("$.distinctProblemsSolved").value(0))
                .andExpect(jsonPath("$.totalSubmissions").value(0))
                .andExpect(jsonPath("$.acceptedSubmissions").value(0))
                .andExpect(jsonPath("$.wrongAnswerSubmissions").value(0))
                .andExpect(jsonPath("$.otherErrorSubmissions").value(0))
                .andExpect(jsonPath("$.successRate").value(0.0))
                .andExpect(jsonPath("$.currentStreakDays").value(0))
                .andExpect(jsonPath("$.difficulty.easySolved").value(0))
                .andExpect(jsonPath("$.difficulty.mediumSolved").value(0))
                .andExpect(jsonPath("$.difficulty.hardSolved").value(0))
                .andExpect(jsonPath("$.recentSubmissions").isArray())
                .andExpect(jsonPath("$.recentSubmissions").isEmpty())
                .andExpect(jsonPath("$.topicStats").isArray())
                .andExpect(jsonPath("$.topicStats").isEmpty())
                .andExpect(jsonPath("$.weakTopics").isArray())
                .andExpect(jsonPath("$.weakTopics").isEmpty());

        verify(studentService).getDashboardStatistics("alice_dev");
    }

    @Test
    @DisplayName("GET /api/student/dashboard-stats includes topicStats and weakTopics in response")
    void testDashboardStatsIncludesTopicStatsAndWeakTopics() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        TopicStatsDto graphs = new TopicStatsDto(
                "Graphs", 2, 2, 0, 3, 0, 2, 1, 0.0, true, "WEAK"
        );
        TopicStatsDto arrays = new TopicStatsDto(
                "Arrays", 3, 2, 2, 4, 3, 1, 0, 75.0, false, "STRONG"
        );
        StudentDashboardStatsResponse response = new StudentDashboardStatsResponse(
                25L, 2L, 7L, 3L, 3L, 1L, 42.9, 2,
                new DifficultyStatsDto(1, 10, 1, 10, 0, 5),
                Collections.emptyList(),
                List.of(graphs, arrays),
                List.of("Graphs")
        );
        when(studentService.getDashboardStatistics("alice_dev")).thenReturn(response);

        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicStats[0].topic").value("Graphs"))
                .andExpect(jsonPath("$.topicStats[0].totalProblems").value(2))
                .andExpect(jsonPath("$.topicStats[0].distinctAttemptedProblems").value(2))
                .andExpect(jsonPath("$.topicStats[0].distinctSolvedProblems").value(0))
                .andExpect(jsonPath("$.topicStats[0].totalSubmissions").value(3))
                .andExpect(jsonPath("$.topicStats[0].acceptedSubmissions").value(0))
                .andExpect(jsonPath("$.topicStats[0].wrongAnswerSubmissions").value(2))
                .andExpect(jsonPath("$.topicStats[0].otherErrorSubmissions").value(1))
                .andExpect(jsonPath("$.topicStats[0].acceptanceRate").value(0.0))
                .andExpect(jsonPath("$.topicStats[0].weak").value(true))
                .andExpect(jsonPath("$.topicStats[0].strengthLevel").value("WEAK"))
                .andExpect(jsonPath("$.topicStats[1].topic").value("Arrays"))
                .andExpect(jsonPath("$.topicStats[1].weak").value(false))
                .andExpect(jsonPath("$.topicStats[1].strengthLevel").value("STRONG"))
                .andExpect(jsonPath("$.weakTopics[0]").value("Graphs"));

        verify(studentService).getDashboardStatistics("alice_dev");
    }

    // ==========================================
    // Profile Editing & Error Handling Tests (Phase D.2)
    // ==========================================

    @Test
    @DisplayName("PUT /api/student/me without JWT returns HTTP 401")
    void testUpdateProfileWithoutJwtReturns401() throws Exception {
        mockMvc.perform(put("/api/student/me")
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Alice New\",\"email\":\"alice.new@example.com\"}"))
                .andExpect(status().isUnauthorized());

        verify(studentService, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("PUT /api/student/me allows STUDENT to update own profile and ignores client-supplied identity fields")
    void testUpdateProfileStudentSuccessIgnoresIdentityOverrides() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        UserResponse updated = new UserResponse(
                1L,
                "Alice Updated",
                "alice.updated@example.com",
                "alice_dev",
                "STUDENT",
                alice.getCreatedAt(),
                "/api/student/me/photo",
                "Student profile updated successfully."
        );
        when(studentService.updateProfile(eq("alice_dev"), any(UpdateProfileRequest.class))).thenReturn(updated);

        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 999,
                                  "username": "bob_dev",
                                  "role": "ADMIN",
                                  "fullName": "Alice Updated",
                                  "email": "alice.updated@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice.updated@example.com"))
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.profilePhotoUrl").value("/api/student/me/photo"));

        verify(studentService).updateProfile(eq("alice_dev"), any(UpdateProfileRequest.class));
        verify(studentService, never()).updateProfile(eq("bob_dev"), any());
    }

    @Test
    @DisplayName("PUT /api/student/me forbids ADMIN role with HTTP 403")
    void testUpdateProfileAdminReturns403() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setFullName("Admin User");
        admin.setEmail("admin@example.com");
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Admin Renamed\",\"email\":\"admin@example.com\"}"))
                .andExpect(status().isForbidden());

        verify(studentService, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("PUT /api/student/me rejects blank fullName, invalid email, and oversized fields with HTTP 400")
    void testUpdateProfileValidationErrorsReturn400() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"   \",\"email\":\"alice@example.com\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Alice\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        String longName = "A".repeat(101);
        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"" + longName + "\",\"email\":\"alice@example.com\"}"))
                .andExpect(status().isBadRequest());

        String longEmail = "a".repeat(145) + "@example.com";
        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Alice\",\"email\":\"" + longEmail + "\"}"))
                .andExpect(status().isBadRequest());

        verify(studentService, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("PUT /api/student/me returns HTTP 409 when email already belongs to another user")
    void testUpdateProfileDuplicateEmailReturns409() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        when(studentService.updateProfile(eq("alice_dev"), any(UpdateProfileRequest.class)))
                .thenThrow(new DuplicateResourceException("An account with this email address already exists."));

        mockMvc.perform(put("/api/student/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Alice\",\"email\":\"bob@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An account with this email address already exists."));
    }

    @Test
    @DisplayName("GET /api/student/me/photo returns HTTP 404 when photo file is missing from storage")
    void testMissingProfilePhotoReturns404() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        when(studentService.getProfilePhoto("alice_dev"))
                .thenThrow(new ProfilePhotoNotFoundException());

        mockMvc.perform(get("/api/student/me/photo")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Profile photo was not found."));
    }

    @Test
    @DisplayName("POST /api/student/me/photo returns HTTP 413 when MaxUploadSizeExceededException is thrown")
    void testOversizedProfilePhotoReturns413() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", new byte[] {1, 2, 3});
        when(studentService.updateProfilePhoto(eq("alice_dev"), any()))
                .thenThrow(new org.springframework.web.multipart.MaxUploadSizeExceededException(5L * 1024 * 1024));

        mockMvc.perform(multipart("/api/student/me/photo")
                        .file(file)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.message").value("Uploaded file exceeds the maximum allowed size of 5 MB."));
    }

    // ==========================================
    // Password Change Endpoint Security Tests (Phase D.4)
    // ==========================================

    @Test
    @DisplayName("PUT /api/student/me/password without JWT returns HTTP 401")
    void testChangePasswordWithoutJwtReturns401() throws Exception {
        mockMvc.perform(put("/api/student/me/password")
                        .contentType(APPLICATION_JSON)
                        .content("{\"currentPassword\":\"oldPass1\",\"newPassword\":\"newPass2\",\"confirmPassword\":\"newPass2\"}"))
                .andExpect(status().isUnauthorized());

        verify(studentService, never()).changePassword(any(), any());
    }

    @Test
    @DisplayName("PUT /api/student/me/password forbids ADMIN role with HTTP 403")
    void testChangePasswordAdminReturns403() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setFullName("Admin User");
        admin.setEmail("admin@example.com");
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(put("/api/student/me/password")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"currentPassword\":\"oldPass1\",\"newPassword\":\"newPass2\",\"confirmPassword\":\"newPass2\"}"))
                .andExpect(status().isForbidden());

        verify(studentService, never()).changePassword(any(), any());
    }

    @Test
    @DisplayName("PUT /api/student/me/password allows STUDENT and returns safe UserResponse without password fields")
    void testChangePasswordStudentSuccess() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        UserResponse safeResponse = new UserResponse(
                1L,
                "Alice Smith",
                "alice@example.com",
                "alice_dev",
                "STUDENT",
                alice.getCreatedAt(),
                "Password updated successfully."
        );
        when(studentService.changePassword(eq("alice_dev"), any(ChangePasswordRequest.class)))
                .thenReturn(safeResponse);

        mockMvc.perform(put("/api/student/me/password")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"currentPassword\":\"oldPass1\",\"newPassword\":\"newPass2\",\"confirmPassword\":\"newPass2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated successfully."))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());

        verify(studentService).changePassword(eq("alice_dev"), any(ChangePasswordRequest.class));
    }

    @Test
    @DisplayName("PUT /api/student/me/password rejects short or blank password fields with HTTP 400")
    void testChangePasswordValidationReturns400() throws Exception {
        String aliceToken = jwtService.generateToken(alice);

        mockMvc.perform(put("/api/student/me/password")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"currentPassword\":\"\",\"newPassword\":\"newPass2\",\"confirmPassword\":\"newPass2\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/student/me/password")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"currentPassword\":\"oldPass1\",\"newPassword\":\"12345\",\"confirmPassword\":\"12345\"}"))
                .andExpect(status().isBadRequest());

        verify(studentService, never()).changePassword(any(), any());
    }

    // ==========================================
    // Student Role Enforcement on GET Endpoints (Phase D.6)
    // ==========================================

    @Test
    @DisplayName("GET /api/student/me forbids ADMIN role with HTTP 403")
    void testGetProfileAdminReturns403() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setFullName("Admin User");
        admin.setEmail("admin@example.com");
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/student/me"));

        verify(studentService, never()).getProfile(any());
    }

    @Test
    @DisplayName("GET /api/student/dashboard-stats forbids ADMIN role with HTTP 403")
    void testGetDashboardStatsAdminReturns403() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setFullName("Admin User");
        admin.setEmail("admin@example.com");
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/student/dashboard-stats")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/student/dashboard-stats"));

        verify(studentService, never()).getDashboardStatistics(any());
    }

    @Test
    @DisplayName("GET /api/student/activity-calendar enforces auth, ROLE_STUDENT, validation, and identity isolation")
    void testActivityCalendarSecurityAndIsolation() throws Exception {
        // 401 when unauthenticated
        mockMvc.perform(get("/api/student/activity-calendar?year=2026"))
                .andExpect(status().isUnauthorized());

        // 403 when ADMIN
        User admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setEmail("admin@example.com");
        admin.setFullName("Admin User");
        admin.setRole("ADMIN");
        String adminToken = jwtService.generateToken(admin);
        mockMvc.perform(get("/api/student/activity-calendar?year=2026")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // 400 when year is non-numeric
        String aliceToken = jwtService.generateToken(alice);
        mockMvc.perform(get("/api/student/activity-calendar?year=abc")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Year must be a valid integer."));

        // 200 strictly scoped to JWT principal (ignores userId/username query overrides)
        ActivityCalendarResponse calendar = new ActivityCalendarResponse(
                2026, 5L, 3L, 2, 2, 4,
                java.time.LocalDate.of(2026, 12, 27),
                List.of(2026),
                List.of(new ActivityDayDto(java.time.LocalDate.of(2026, 12, 27), 3L, 2L, true, 2))
        );
        when(studentService.getActivityCalendar("alice_dev", 2026)).thenReturn(calendar);

        mockMvc.perform(get("/api/student/activity-calendar?year=2026&userId=2&username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.totalSubmissions").value(5))
                .andExpect(jsonPath("$.acceptedSubmissions").value(3))
                .andExpect(jsonPath("$.totalActiveDays").value(2))
                .andExpect(jsonPath("$.currentStreak").value(2))
                .andExpect(jsonPath("$.longestStreak").value(4))
                .andExpect(jsonPath("$.days[0].active").value(true))
                .andExpect(jsonPath("$.days[0].activityLevel").value(2));

        verify(studentService).getActivityCalendar("alice_dev", 2026);
        verify(studentService, never()).getActivityCalendar(eq("bob_dev"), any());
    }
}
