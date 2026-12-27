package com.codearena.controller;

import com.codearena.dto.ProblemResponse;
import com.codearena.dto.SampleExecutionRequest;
import com.codearena.dto.SampleExecutionResponse;
import com.codearena.dto.SampleTestCaseResponse;
import com.codearena.dto.SampleTestCaseResultDto;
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
import com.codearena.service.SampleExecutionService;
import org.springframework.http.MediaType;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    @MockitoBean
    private SampleExecutionService sampleExecutionService;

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
                .andExpect(jsonPath("$[0].topic").value("Fundamentals"))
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
                .andExpect(jsonPath("$.topic").value("Fundamentals"))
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
        mockMvc.perform(get("/api/problems/7/samples"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/problems/{id}/samples returns visible samples without hidden property")
    void getSampleTestCasesReturnsSafeStudentPayload() throws Exception {
        SampleTestCaseResponse first = new SampleTestCaseResponse(12L, 1, "4\n2 7 11 15\n9", "0 1");
        SampleTestCaseResponse second = new SampleTestCaseResponse(13L, 2, "3\n3 2 4\n6", "1 2");
        when(problemService.getSampleTestCases(11L)).thenReturn(List.of(first, second));

        mockMvc.perform(get("/api/problems/11/samples")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].sortOrder").value(1))
                .andExpect(jsonPath("$[0].inputData").value("4\n2 7 11 15\n9"))
                .andExpect(jsonPath("$[0].expectedOutput").value("0 1"))
                .andExpect(jsonPath("$[0].hidden").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(13))
                .andExpect(jsonPath("$[1].sortOrder").value(2))
                .andExpect(jsonPath("$[1].hidden").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/problems/{id}/samples returns 404 when problem does not exist")
    void getSampleTestCasesReturnsNotFoundWhenProblemMissing() throws Exception {
        when(problemService.getSampleTestCases(999L)).thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(get("/api/problems/999/samples")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Problem with ID 999 was not found."));
    }

    @Test
    @DisplayName("GET /api/problems/{id}/samples returns 400 for non-numeric or non-positive ID")
    void getSampleTestCasesRejectsInvalidIds() throws Exception {
        mockMvc.perform(get("/api/problems/abc/samples")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Problem ID must be a positive integer."));

        when(problemService.getSampleTestCases(0L))
                .thenThrow(new ValidationException("Problem ID must be a positive integer."));

        mockMvc.perform(get("/api/problems/0/samples")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Problem ID must be a positive integer."));
    }

    @Test
    @DisplayName("POST /api/problems/{id}/run-samples requires JWT authentication")
    void runSamplesRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/problems/11/run-samples")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"java\",\"sourceCode\":\"class Solution {}\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/problems/{id}/run-samples returns sample results for authenticated student")
    void runSamplesReturnsExecutionResponse() throws Exception {
        SampleTestCaseResultDto caseResult = new SampleTestCaseResultDto(
                1, 1, "PASSED", true, "4\n2 7 11 15\n9", "0 1", "0 1", 120L, 1024L, null
        );
        SampleExecutionResponse serviceResponse = new SampleExecutionResponse(
                "PASSED", 1, 1, 1, null, null, List.of(caseResult)
        );
        when(sampleExecutionService.runSamples(eq(11L), any(SampleExecutionRequest.class)))
                .thenReturn(serviceResponse);

        mockMvc.perform(post("/api/problems/11/run-samples")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"java\",\"sourceCode\":\"class Solution {}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallStatus").value("PASSED"))
                .andExpect(jsonPath("$.passedCount").value(1))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.evaluatedCount").value(1))
                .andExpect(jsonPath("$.cases[0].caseNumber").value(1))
                .andExpect(jsonPath("$.cases[0].passed").value(true))
                .andExpect(jsonPath("$.cases[0].status").value("PASSED"));
    }

    @Test
    @DisplayName("POST /api/problems/{id}/run-samples returns 404 when problem missing and 400 on blank payload")
    void runSamplesValidatesAndHandlesMissingProblem() throws Exception {
        when(sampleExecutionService.runSamples(eq(999L), any(SampleExecutionRequest.class)))
                .thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(post("/api/problems/999/run-samples")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"java\",\"sourceCode\":\"class Solution {}\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Problem with ID 999 was not found."));

        mockMvc.perform(post("/api/problems/11/run-samples")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"\",\"sourceCode\":\"class Solution {}\"}"))
                .andExpect(status().isBadRequest());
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
