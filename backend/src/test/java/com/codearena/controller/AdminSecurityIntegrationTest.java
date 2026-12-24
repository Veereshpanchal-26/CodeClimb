package com.codearena.controller;

import com.codearena.dto.UserResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.StudentService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AdminSecurityIntegrationTest
 * 
 * Verifies role-based access control (RBAC) across public, student, and admin APIs:
 * 1. Unauthenticated requests to /api/admin/** return HTTP 401 Unauthorized.
 * 2. Authenticated STUDENT requests to /api/admin/** return HTTP 403 Forbidden.
 * 3. Authenticated ADMIN requests to /api/admin/** return HTTP 200 OK.
 * 4. Existing student APIs (e.g. /api/student/me) continue functioning as expected.
 */
@WebMvcTest(controllers = {AdminController.class, StudentController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class AdminSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private StudentService studentService;

    private User studentUser;
    private User adminUser;

    @BeforeEach
    void setUp() {
        studentUser = new User();
        studentUser.setId(101L);
        studentUser.setFullName("Student Coder");
        studentUser.setEmail("student@codeclimb.local");
        studentUser.setUsername("student_coder");
        studentUser.setPasswordHash("$2a$10$hashedStudentPassword123");
        studentUser.setRole("STUDENT");
        studentUser.setCreatedAt(LocalDateTime.now());

        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setFullName("Platform Admin");
        adminUser.setEmail("admin@codeclimb.local");
        adminUser.setUsername("super_admin");
        adminUser.setPasswordHash("$2a$10$hashedAdminPassword123");
        adminUser.setRole("ADMIN");
        adminUser.setCreatedAt(LocalDateTime.now());
    }

    @Test
    @DisplayName("Unauthenticated request to /api/admin/me returns HTTP 401 Unauthorized")
    void unauthenticatedRequestToAdminApiReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/admin/me"));
    }

    @Test
    @DisplayName("Authenticated STUDENT request to /api/admin/me returns HTTP 403 Forbidden")
    void studentRequestToAdminApiReturns403() throws Exception {
        String studentToken = jwtService.generateToken(studentUser);

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access denied. Admin privileges required."))
                .andExpect(jsonPath("$.path").value("/api/admin/me"));
    }

    @Test
    @DisplayName("Authenticated ADMIN request to /api/admin/me returns HTTP 200 OK")
    void adminRequestToAdminApiReturns200() throws Exception {
        String adminToken = jwtService.generateToken(adminUser);

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.username").value("super_admin"))
                .andExpect(jsonPath("$.message").value("Admin security foundation active."));
    }

    @Test
    @DisplayName("Existing student API /api/student/me remains functional for authenticated students")
    void studentApiRemainsAccessibleForStudent() throws Exception {
        String studentToken = jwtService.generateToken(studentUser);
        UserResponse mockResponse = UserResponse.fromEntity(studentUser, "Profile fetched");
        when(studentService.getProfile("student_coder")).thenReturn(mockResponse);

        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("student_coder"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }
}
