package com.codearena.controller;

import com.codearena.dto.ProblemResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.ProblemService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProblemController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class ProblemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ProblemService problemService;

    private String studentToken;

    @BeforeEach
    void setUp() {
        var student = new User();
        student.setId(1L);
        student.setFullName("Test Student");
        student.setEmail("student@example.com");
        student.setUsername("test_student");
        student.setRole("STUDENT");
        studentToken = jwtService.generateToken(student);
    }

    @Test
    @DisplayName("GET /api/problems returns the full list of available problems")
    void getAllProblemsReturnsList() throws Exception {
        when(problemService.getAllProblems()).thenReturn(List.of(problemResponse()));

        mockMvc.perform(get("/api/problems")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].difficulty").value("Easy"))
                .andExpect(jsonPath("$[0].inputDescription").value("Read input"))
                .andExpect(jsonPath("$[0].constraints").value("n >= 1"));
    }

    @Test
    @DisplayName("GET /api/problems/{id} returns complete problem details")
    void getProblemByIdReturnsDetails() throws Exception {
        when(problemService.getProblemById(7L)).thenReturn(problemResponse());

        mockMvc.perform(get("/api/problems/7")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Sample problem"))
                .andExpect(jsonPath("$.description").value("Complete description"))
                .andExpect(jsonPath("$.sampleInput").value("1"))
                .andExpect(jsonPath("$.sampleOutput").value("1"));
    }

    @Test
    @DisplayName("GET /api/problems/{id} returns 400 for a non-numeric ID")
    void getProblemByIdRejectsNonNumericId() throws Exception {
        mockMvc.perform(get("/api/problems/not-a-number")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Problem ID must be a positive integer."));
    }

    @Test
    @DisplayName("GET /api/problems/{id} returns 400 for a non-positive ID")
    void getProblemByIdRejectsNonPositiveId() throws Exception {
        when(problemService.getProblemById(0L))
                .thenThrow(new ValidationException("Problem ID must be a positive integer."));

        mockMvc.perform(get("/api/problems/0")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Problem ID must be a positive integer."));
    }

    @Test
    @DisplayName("GET /api/problems/{id} returns 404 when the problem does not exist")
    void getProblemByIdReturnsNotFound() throws Exception {
        when(problemService.getProblemById(999L)).thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(get("/api/problems/999")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Problem with ID 999 was not found."));
    }

    @Test
    @DisplayName("Problem endpoints require the existing JWT authentication")
    void problemEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/problems"))
                .andExpect(status().isUnauthorized());
    }

    private ProblemResponse problemResponse() {
        Problem problem = new Problem();
        problem.setId(7L);
        problem.setTitle("Sample problem");
        problem.setDescription("Complete description");
        problem.setDifficulty(ProblemDifficulty.EASY);
        problem.setInputDescription("Read input");
        problem.setOutputDescription("Write output");
        problem.setSampleInput("1");
        problem.setSampleOutput("1");
        problem.setConstraints("n >= 1");
        problem.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));
        return ProblemResponse.fromEntity(problem);
    }
}
