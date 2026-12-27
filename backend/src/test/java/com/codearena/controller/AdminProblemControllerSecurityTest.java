package com.codearena.controller;

import com.codearena.dto.ProblemRequest;
import com.codearena.dto.ProblemResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.User;
import com.codearena.exception.ConflictException;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.ProblemService;
import com.codearena.service.SampleExecutionService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AdminProblemControllerSecurityTest
 * 
 * Verifies role-based access control, HTTP status codes, validation, and headers
 * across the admin problem REST API (/api/admin/problems/**) and public problem endpoints.
 * Exercises the realistic Spring Security filter chain with cryptographic JWT tokens.
 */
@WebMvcTest(controllers = {AdminProblemController.class, ProblemController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class AdminProblemControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ProblemService problemService;

    @MockitoBean
    private SampleExecutionService sampleExecutionService;

    private User adminUser;
    private User studentUser;
    private String adminToken;
    private String studentToken;

    @BeforeEach
    void setUp() {
        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setFullName("Platform Admin");
        adminUser.setEmail("admin@codeclimb.local");
        adminUser.setUsername("admin_super");
        adminUser.setRole("ADMIN");
        adminToken = jwtService.generateToken(adminUser);

        studentUser = new User();
        studentUser.setId(2L);
        studentUser.setFullName("Student Coder");
        studentUser.setEmail("student@codeclimb.local");
        studentUser.setUsername("student_dev");
        studentUser.setRole("STUDENT");
        studentToken = jwtService.generateToken(studentUser);
    }

    private String createValidProblemJson(String title, String difficulty) {
        return String.format("""
            {
                "title": "%s",
                "difficulty": "%s",
                "topic": "Arrays",
                "description": "Description of %s.",
                "inputDescription": "Input format description.",
                "outputDescription": "Output format description.",
                "sampleInput": "1 2",
                "sampleOutput": "3",
                "constraints": "1 <= N <= 100"
            }
            """, title, difficulty, title);
    }

    private ProblemResponse createSampleResponse(Long id, String title, ProblemDifficulty difficulty) {
        Problem p = new Problem();
        p.setId(id);
        p.setTitle(title);
        p.setDifficulty(difficulty);
        p.setTopic("Arrays");
        p.setDescription("Description of " + title + ".");
        p.setInputDescription("Input format description.");
        p.setOutputDescription("Output format description.");
        p.setSampleInput("1 2");
        p.setSampleOutput("3");
        p.setConstraints("1 <= N <= 100");
        p.setCreatedAt(LocalDateTime.of(2026, 3, 1, 10, 0));
        return ProblemResponse.fromEntity(p);
    }

    @Test
    @DisplayName("1. ADMIN can successfully create a problem and receive HTTP 201 with Location header")
    void adminCanCreateProblem() throws Exception {
        ProblemResponse response = createSampleResponse(10L, "Two Sum", ProblemDifficulty.EASY);
        when(problemService.createProblem(any(ProblemRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/admin/problems")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Two Sum", "EASY")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/problems/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Two Sum"))
                .andExpect(jsonPath("$.difficulty").value("Easy"))
                .andExpect(jsonPath("$.topic").value("Arrays"));

        verify(problemService).createProblem(any(ProblemRequest.class));
    }

    @Test
    @DisplayName("2. ADMIN can successfully update a problem and receive HTTP 200 OK")
    void adminCanUpdateProblem() throws Exception {
        ProblemResponse updated = createSampleResponse(10L, "Two Sum Updated", ProblemDifficulty.MEDIUM);
        when(problemService.updateProblem(eq(10L), any(ProblemRequest.class))).thenReturn(updated);

        mockMvc.perform(put("/api/admin/problems/10")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Two Sum Updated", "MEDIUM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Two Sum Updated"))
                .andExpect(jsonPath("$.difficulty").value("Medium"))
                .andExpect(jsonPath("$.topic").value("Arrays"));

        verify(problemService).updateProblem(eq(10L), any(ProblemRequest.class));
    }

    @Test
    @DisplayName("3. ADMIN can successfully delete an eligible problem and receive HTTP 204 No Content")
    void adminCanDeleteEligibleProblem() throws Exception {
        doNothing().when(problemService).deleteProblem(10L);

        mockMvc.perform(delete("/api/admin/problems/10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        verify(problemService).deleteProblem(10L);
    }

    @Test
    @DisplayName("4. Unauthenticated user cannot create a problem (HTTP 401 Unauthorized)")
    void unauthenticatedUserCannotCreateProblem() throws Exception {
        mockMvc.perform(post("/api/admin/problems")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Two Sum", "EASY")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));

        verifyNoInteractions(problemService);
    }

    @Test
    @DisplayName("5. STUDENT cannot create a problem (HTTP 403 Forbidden)")
    void studentCannotCreateProblem() throws Exception {
        mockMvc.perform(post("/api/admin/problems")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Two Sum", "EASY")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access denied. Admin privileges required."));

        verifyNoInteractions(problemService);
    }

    @Test
    @DisplayName("6. STUDENT cannot update a problem (HTTP 403 Forbidden)")
    void studentCannotUpdateProblem() throws Exception {
        mockMvc.perform(put("/api/admin/problems/1")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Updated", "EASY")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        verifyNoInteractions(problemService);
    }

    @Test
    @DisplayName("7. STUDENT cannot delete a problem (HTTP 403 Forbidden)")
    void studentCannotDeleteProblem() throws Exception {
        mockMvc.perform(delete("/api/admin/problems/1")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        verifyNoInteractions(problemService);
    }

    @Test
    @DisplayName("8. Invalid request payload returns HTTP 400 Bad Request")
    void invalidRequestReturns400() throws Exception {
        String invalidJson = """
            {
                "title": "   ",
                "difficulty": null,
                "description": "",
                "inputDescription": "",
                "outputDescription": "",
                "sampleInput": "",
                "sampleOutput": "",
                "constraints": ""
            }
            """;

        mockMvc.perform(post("/api/admin/problems")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));

        verifyNoInteractions(problemService);
    }

    @Test
    @DisplayName("9. Duplicate title returns HTTP 409 Conflict")
    void duplicateTitleReturns409() throws Exception {
        when(problemService.createProblem(any(ProblemRequest.class)))
                .thenThrow(new DuplicateResourceException("A problem with the title 'Two Sum' already exists."));

        mockMvc.perform(post("/api/admin/problems")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Two Sum", "EASY")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("A problem with the title 'Two Sum' already exists."));
    }

    @Test
    @DisplayName("10. Updating a nonexistent problem returns HTTP 404 Not Found")
    void updatingNonexistentProblemReturns404() throws Exception {
        when(problemService.updateProblem(eq(999L), any(ProblemRequest.class)))
                .thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(put("/api/admin/problems/999")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Any", "EASY")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Problem with ID 999 was not found."));
    }

    @Test
    @DisplayName("11. Deleting a nonexistent problem returns HTTP 404 Not Found")
    void deletingNonexistentProblemReturns404() throws Exception {
        doThrow(new ProblemNotFoundException(999L)).when(problemService).deleteProblem(999L);

        mockMvc.perform(delete("/api/admin/problems/999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Problem with ID 999 was not found."));
    }

    @Test
    @DisplayName("12. Deleting a problem with historical submissions returns HTTP 409 Conflict")
    void deletingProblemWithSubmissionsReturns409() throws Exception {
        doThrow(new ConflictException("Cannot delete problem 'Add Two Numbers' (ID: 2) because 5 student submission(s) reference it. Deletion is blocked to preserve student history."))
                .when(problemService).deleteProblem(2L);

        mockMvc.perform(delete("/api/admin/problems/2")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Cannot delete problem 'Add Two Numbers' (ID: 2) because 5 student submission(s) reference it. Deletion is blocked to preserve student history."));
    }

    @Test
    @DisplayName("13. Successful creation includes the correct Location header (/api/problems/{id})")
    void creationIncludesCorrectLocationHeader() throws Exception {
        ProblemResponse response = createSampleResponse(42L, "Reverse String", ProblemDifficulty.MEDIUM);
        when(problemService.createProblem(any(ProblemRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/admin/problems")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createValidProblemJson("Reverse String", "MEDIUM")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/problems/42"));
    }

    @Test
    @DisplayName("14. Existing student-facing problem GET endpoints continue working")
    void studentProblemEndpointsContinueWorking() throws Exception {
        ProblemResponse p1 = createSampleResponse(1L, "Hello World", ProblemDifficulty.EASY);
        when(problemService.getAllProblems()).thenReturn(List.of(p1));
        when(problemService.getProblemById(1L)).thenReturn(p1);

        // Student accessing /api/problems
        mockMvc.perform(get("/api/problems")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Hello World"));

        // Student accessing /api/problems/1
        mockMvc.perform(get("/api/problems/1")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Hello World"));

        // Admin /api/admin/problems (requires ADMIN)
        mockMvc.perform(get("/api/admin/problems")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        // Admin /api/admin/problems with STUDENT role fails (403)
        mockMvc.perform(get("/api/admin/problems")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }
}
