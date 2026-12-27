package com.codearena.controller;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.ProblemResponse;
import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionResponse;
import com.codearena.dto.TestCaseRequest;
import com.codearena.dto.TestCaseResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.CodeExecutionService;
import com.codearena.service.JwtService;
import com.codearena.service.ProblemService;
import com.codearena.service.SampleExecutionService;
import com.codearena.service.SubmissionService;
import com.codearena.service.TestCaseService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TestCaseEndToEndVerificationTest
 * 
 * Verifies end-to-end integration across Admin Test Case Management, Security Isolation,
 * Student Problem Exposure Prevention, and Run Code vs Submit boundaries.
 */
@WebMvcTest(controllers = {
        AdminTestCaseController.class,
        ProblemController.class,
        SubmissionController.class,
        CodeExecutionController.class
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class TestCaseEndToEndVerificationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private TestCaseService testCaseService;

    @MockitoBean
    private ProblemService problemService;

    @MockitoBean
    private SampleExecutionService sampleExecutionService;

    @MockitoBean
    private SubmissionService submissionService;

    @MockitoBean
    private CodeExecutionService codeExecutionService;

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

    // =========================================================================
    // 1. ADMIN TEST CASE CRUD & MULTILINE PRESERVATION
    // =========================================================================

    @Test
    @DisplayName("Admin can create sample test case with exact multiline formatting preserved")
    void adminCanCreateSampleTestCase() throws Exception {
        Long problemId = 50L;
        String multilineInput = "4\n1 2\n3 4\n";
        String multilineOutput = "3\n7\n";

        TestCaseResponse created = new TestCaseResponse(1L, problemId, multilineInput, multilineOutput, false, 0, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(problemId), any(TestCaseRequest.class))).thenReturn(created);

        String jsonPayload = """
            {
                "inputData": "4\\n1 2\\n3 4\\n",
                "expectedOutput": "3\\n7\\n",
                "hidden": false,
                "sortOrder": 0
            }
            """;

        mockMvc.perform(post("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPayload))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/problems/50/test-cases/1"))
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.problemId", is(50)))
                .andExpect(jsonPath("$.hidden", is(false)))
                .andExpect(jsonPath("$.inputData", is(multilineInput)))
                .andExpect(jsonPath("$.expectedOutput", is(multilineOutput)));
    }

    @Test
    @DisplayName("Admin can create hidden test case with exact multiline formatting preserved")
    void adminCanCreateHiddenTestCase() throws Exception {
        Long problemId = 50L;
        String multilineInput = "1000\n999 1\n";
        String multilineOutput = "1000\n";

        TestCaseResponse created = new TestCaseResponse(2L, problemId, multilineInput, multilineOutput, true, 1, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(problemId), any(TestCaseRequest.class))).thenReturn(created);

        String jsonPayload = """
            {
                "inputData": "1000\\n999 1\\n",
                "expectedOutput": "1000\\n",
                "hidden": true,
                "sortOrder": 1
            }
            """;

        mockMvc.perform(post("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPayload))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/problems/50/test-cases/2"))
                .andExpect(jsonPath("$.id", is(2)))
                .andExpect(jsonPath("$.hidden", is(true)))
                .andExpect(jsonPath("$.inputData", is(multilineInput)))
                .andExpect(jsonPath("$.expectedOutput", is(multilineOutput)));
    }

    @Test
    @DisplayName("Admin can list all test cases for problem (both sample and hidden)")
    void adminCanListBothSampleAndHiddenTestCases() throws Exception {
        Long problemId = 50L;
        List<TestCaseResponse> list = List.of(
                new TestCaseResponse(1L, problemId, "1 2\n", "3\n", false, 0, LocalDateTime.now()),
                new TestCaseResponse(2L, problemId, "10 20\n", "30\n", true, 1, LocalDateTime.now())
        );
        when(testCaseService.getTestCasesByProblemId(problemId)).thenReturn(list);

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].hidden", is(false)))
                .andExpect(jsonPath("$[1].hidden", is(true)));
    }

    @Test
    @DisplayName("Admin can update an existing test case")
    void adminCanUpdateTestCase() throws Exception {
        Long problemId = 50L;
        Long testCaseId = 2L;
        TestCaseResponse updated = new TestCaseResponse(testCaseId, problemId, "50 50\n", "100\n", true, 2, LocalDateTime.now());
        when(testCaseService.updateTestCase(eq(problemId), eq(testCaseId), any(TestCaseRequest.class))).thenReturn(updated);

        String jsonPayload = """
            {
                "inputData": "50 50\\n",
                "expectedOutput": "100\\n",
                "hidden": true,
                "sortOrder": 2
            }
            """;

        mockMvc.perform(put("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(2)))
                .andExpect(jsonPath("$.sortOrder", is(2)))
                .andExpect(jsonPath("$.inputData", is("50 50\n")));
    }

    @Test
    @DisplayName("Admin can delete a test case with HTTP 204 No Content")
    void adminCanDeleteTestCase() throws Exception {
        Long problemId = 50L;
        Long testCaseId = 2L;
        doNothing().when(testCaseService).deleteTestCase(problemId, testCaseId);

        mockMvc.perform(delete("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        verify(testCaseService).deleteTestCase(problemId, testCaseId);
    }

    // =========================================================================
    // 2. SECURITY & ROLE ISOLATION
    // =========================================================================

    @Test
    @DisplayName("Student requests to /api/admin/** return HTTP 403 Forbidden")
    void studentRequestsToAdminEndpointReturnForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/problems/50/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));

        mockMvc.perform(post("/api/admin/problems/50/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inputData\":\"1\",\"expectedOutput\":\"1\",\"hidden\":false,\"sortOrder\":0}"))
                .andExpect(status().isForbidden());

        verify(testCaseService, never()).getTestCasesByProblemId(any());
        verify(testCaseService, never()).createTestCase(any(), any());
    }

    @Test
    @DisplayName("Unauthenticated requests return HTTP 401 Unauthorized")
    void unauthenticatedRequestsReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/problems/50/test-cases"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/problems/50/test-cases")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inputData\":\"1\",\"expectedOutput\":\"1\",\"hidden\":false,\"sortOrder\":0}"))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // 3. STUDENT PROBLEM ENDPOINT DOES NOT EXPOSE HIDDEN TEST CASES
    // =========================================================================

    @Test
    @DisplayName("Student problem detail endpoint /api/problems/{id} exposes only problem specification, never test cases")
    void studentProblemDetailNeverExposesHiddenTestCases() throws Exception {
        Long problemId = 50L;
        Problem problem = new Problem();
        problem.setId(problemId);
        problem.setTitle("Binary Search");
        problem.setDescription("Find target index in sorted array.");
        problem.setDifficulty(ProblemDifficulty.MEDIUM);
        problem.setInputDescription("Array and target.");
        problem.setOutputDescription("Index.");
        problem.setSampleInput("[-1,0,3,5,9,12]\n9");
        problem.setSampleOutput("4");
        problem.setConstraints("1 <= nums.length <= 10^4");

        ProblemResponse problemResponse = ProblemResponse.fromEntity(problem);
        when(problemService.getProblemById(problemId)).thenReturn(problemResponse);

        mockMvc.perform(get("/api/problems/{id}", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(50)))
                .andExpect(jsonPath("$.title", is("Binary Search")))
                .andExpect(jsonPath("$.sampleInput", is("[-1,0,3,5,9,12]\n9")))
                .andExpect(jsonPath("$.sampleOutput", is("4")))
                // Ensure no hidden test cases or test case lists exist in response
                .andExpect(jsonPath("$.testCases").doesNotExist())
                .andExpect(jsonPath("$.hiddenTestCases").doesNotExist());
    }

    // =========================================================================
    // 4. RUN CODE VS SUBMIT VERIFICATION
    // =========================================================================

    @Test
    @DisplayName("Run Code executes stdin via /api/execute without recording a submission")
    void runCodeExecutesStdinWithoutCreatingSubmission() throws Exception {
        CodeExecutionResponse execResponse = new CodeExecutionResponse();
        execResponse.setStatus("SUCCESS");
        execResponse.setStdout("Hello World\n");
        execResponse.setTime("15 ms");
        execResponse.setMemory(2048);

        when(codeExecutionService.execute(any(CodeExecutionRequest.class))).thenReturn(execResponse);

        String runPayload = """
            {
                "language": "python",
                "sourceCode": "print('Hello World')",
                "stdin": "test input"
            }
            """;

        mockMvc.perform(post("/api/execute")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(runPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.stdout", is("Hello World\n")))
                .andExpect(jsonPath("$.time", is("15 ms")));

        // Verify submissionService was NOT touched by Run Code
        verify(submissionService, never()).submit(any(), any());
    }

    @Test
    @DisplayName("Submit endpoint evaluates test cases and returns status without leaking hidden test case data")
    void submitEvaluatesAndDoesNotLeakHiddenTestCaseData() throws Exception {
        Long problemId = 50L;
        SubmissionResponse subResponse = new SubmissionResponse();
        subResponse.setId(1001L);
        subResponse.setProblemId(problemId);
        subResponse.setStatus("ACCEPTED");
        subResponse.setPassedTestCases(2);
        subResponse.setTotalTestCases(2);
        subResponse.setExecutionTimeMs(45L);
        subResponse.setMemoryKb(4096L);
        subResponse.setSubmittedAt(LocalDateTime.now());

        when(submissionService.submit(any(SubmissionRequest.class), eq("student_dev")))
                .thenReturn(subResponse);

        String submitPayload = """
            {
                "problemId": 50,
                "language": "python",
                "sourceCode": "def search(nums, target): return 4"
            }
            """;

        mockMvc.perform(post("/api/submissions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(submitPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1001)))
                .andExpect(jsonPath("$.problemId", is(50)))
                .andExpect(jsonPath("$.status", is("ACCEPTED")))
                .andExpect(jsonPath("$.passedTestCases", is(2)))
                .andExpect(jsonPath("$.totalTestCases", is(2)))
                // Verify no test case inputs or expected outputs are exposed to student
                .andExpect(jsonPath("$.inputData").doesNotExist())
                .andExpect(jsonPath("$.expectedOutput").doesNotExist())
                .andExpect(jsonPath("$.testCases").doesNotExist());
    }
}
