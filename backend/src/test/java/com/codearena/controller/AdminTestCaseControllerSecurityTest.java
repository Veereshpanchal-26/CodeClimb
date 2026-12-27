package com.codearena.controller;

import com.codearena.dto.TestCaseRequest;
import com.codearena.dto.TestCaseResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.TestCaseNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
 * AdminTestCaseControllerSecurityTest
 * 
 * Verifies role-based access control, HTTP status codes, validation, Location headers,
 * and error responses across all administrative test case REST API endpoints:
 * (/api/admin/problems/{problemId}/test-cases/**).
 * 
 * Exercises the realistic Spring Security filter chain with cryptographic JWT tokens.
 */
@WebMvcTest(controllers = {AdminTestCaseController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class AdminTestCaseControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private TestCaseService testCaseService;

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

    private String createValidTestCaseJson(String input, String output, boolean hidden, int sortOrder) {
        return String.format("""
            {
                "inputData": "%s",
                "expectedOutput": "%s",
                "hidden": %b,
                "sortOrder": %d
            }
            """, input.replace("\n", "\\n"), output.replace("\n", "\\n"), hidden, sortOrder);
    }

    // =========================================================================
    // 1. ADMIN can list test cases (200 OK)
    // =========================================================================
    @Test
    @DisplayName("1. ADMIN can list all test cases (both sample and hidden) with HTTP 200")
    void adminCanListTestCases() throws Exception {
        Long problemId = 100L;
        List<TestCaseResponse> responses = List.of(
                new TestCaseResponse(1L, problemId, "1 2\n", "3\n", false, 0, LocalDateTime.now()),
                new TestCaseResponse(2L, problemId, "10 20\n", "30\n", true, 1, LocalDateTime.now())
        );
        when(testCaseService.getTestCasesByProblemId(problemId)).thenReturn(responses);

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(1)))
                .andExpect(jsonPath("$[0].problemId", is(100)))
                .andExpect(jsonPath("$[0].inputData", is("1 2\n")))
                .andExpect(jsonPath("$[0].expectedOutput", is("3\n")))
                .andExpect(jsonPath("$[0].hidden", is(false)))
                .andExpect(jsonPath("$[0].sortOrder", is(0)))
                .andExpect(jsonPath("$[1].id", is(2)))
                .andExpect(jsonPath("$[1].hidden", is(true)))
                .andExpect(jsonPath("$[1].sortOrder", is(1)));

        verify(testCaseService).getTestCasesByProblemId(problemId);
    }

    // =========================================================================
    // 2. ADMIN can retrieve one test case (200 OK)
    // =========================================================================
    @Test
    @DisplayName("2. ADMIN can retrieve a specific test case by ID with HTTP 200")
    void adminCanRetrieveOneTestCase() throws Exception {
        Long problemId = 100L;
        Long testCaseId = 5L;
        TestCaseResponse response = new TestCaseResponse(testCaseId, problemId, "5 10\n", "15\n", false, 2, LocalDateTime.now());
        when(testCaseService.getTestCaseById(problemId, testCaseId)).thenReturn(response);

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(5)))
                .andExpect(jsonPath("$.problemId", is(100)))
                .andExpect(jsonPath("$.inputData", is("5 10\n")))
                .andExpect(jsonPath("$.expectedOutput", is("15\n")))
                .andExpect(jsonPath("$.hidden", is(false)))
                .andExpect(jsonPath("$.sortOrder", is(2)));

        verify(testCaseService).getTestCaseById(problemId, testCaseId);
    }

    // =========================================================================
    // 3. ADMIN can create a sample test case (201 Created with Location header)
    // =========================================================================
    @Test
    @DisplayName("3. ADMIN can create a sample test case with HTTP 201 and Location header")
    void adminCanCreateSampleTestCase() throws Exception {
        Long problemId = 100L;
        Long createdId = 10L;
        TestCaseResponse response = new TestCaseResponse(createdId, problemId, "1 2\n", "3\n", false, 0, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(problemId), any(TestCaseRequest.class))).thenReturn(response);

        String jsonBody = createValidTestCaseJson("1 2\n", "3\n", false, 0);

        mockMvc.perform(post("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/problems/100/test-cases/10"))
                .andExpect(jsonPath("$.id", is(10)))
                .andExpect(jsonPath("$.problemId", is(100)))
                .andExpect(jsonPath("$.hidden", is(false)))
                .andExpect(jsonPath("$.sortOrder", is(0)));

        verify(testCaseService).createTestCase(eq(problemId), any(TestCaseRequest.class));
    }

    // =========================================================================
    // 4. ADMIN can create a hidden test case (201 Created with Location header)
    // =========================================================================
    @Test
    @DisplayName("4. ADMIN can create a hidden test case with HTTP 201 and Location header")
    void adminCanCreateHiddenTestCase() throws Exception {
        Long problemId = 100L;
        Long createdId = 11L;
        TestCaseResponse response = new TestCaseResponse(createdId, problemId, "99 1\n", "100\n", true, 5, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(problemId), any(TestCaseRequest.class))).thenReturn(response);

        String jsonBody = createValidTestCaseJson("99 1\n", "100\n", true, 5);

        mockMvc.perform(post("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/problems/100/test-cases/11"))
                .andExpect(jsonPath("$.id", is(11)))
                .andExpect(jsonPath("$.problemId", is(100)))
                .andExpect(jsonPath("$.hidden", is(true)))
                .andExpect(jsonPath("$.sortOrder", is(5)));

        verify(testCaseService).createTestCase(eq(problemId), any(TestCaseRequest.class));
    }

    // =========================================================================
    // 5. ADMIN can update a test case (200 OK)
    // =========================================================================
    @Test
    @DisplayName("5. ADMIN can update a test case with HTTP 200 OK")
    void adminCanUpdateTestCase() throws Exception {
        Long problemId = 100L;
        Long testCaseId = 10L;
        TestCaseResponse updated = new TestCaseResponse(testCaseId, problemId, "10 20\n", "30\n", true, 3, LocalDateTime.now());
        when(testCaseService.updateTestCase(eq(problemId), eq(testCaseId), any(TestCaseRequest.class))).thenReturn(updated);

        String jsonBody = createValidTestCaseJson("10 20\n", "30\n", true, 3);

        mockMvc.perform(put("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(10)))
                .andExpect(jsonPath("$.inputData", is("10 20\n")))
                .andExpect(jsonPath("$.expectedOutput", is("30\n")))
                .andExpect(jsonPath("$.hidden", is(true)))
                .andExpect(jsonPath("$.sortOrder", is(3)));

        verify(testCaseService).updateTestCase(eq(problemId), eq(testCaseId), any(TestCaseRequest.class));
    }

    // =========================================================================
    // 6. ADMIN can delete a test case (204 No Content)
    // =========================================================================
    @Test
    @DisplayName("6. ADMIN can delete a test case with HTTP 204 No Content")
    void adminCanDeleteTestCase() throws Exception {
        Long problemId = 100L;
        Long testCaseId = 10L;
        doNothing().when(testCaseService).deleteTestCase(problemId, testCaseId);

        mockMvc.perform(delete("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        verify(testCaseService).deleteTestCase(problemId, testCaseId);
    }

    // =========================================================================
    // 7. Unauthenticated GET returns 401
    // =========================================================================
    @Test
    @DisplayName("7. Unauthenticated GET returns HTTP 401 Unauthorized")
    void unauthenticatedGetReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/problems/100/test-cases"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/problems/100/test-cases/1"))
                .andExpect(status().isUnauthorized());

        verify(testCaseService, never()).getTestCasesByProblemId(any());
        verify(testCaseService, never()).getTestCaseById(any(), any());
    }

    // =========================================================================
    // 8. Unauthenticated POST/PUT/DELETE returns 401
    // =========================================================================
    @Test
    @DisplayName("8. Unauthenticated mutation operations (POST, PUT, DELETE) return HTTP 401 Unauthorized")
    void unauthenticatedMutationsReturn401() throws Exception {
        String jsonBody = createValidTestCaseJson("1 2", "3", false, 0);

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/admin/problems/100/test-cases/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/admin/problems/100/test-cases/1"))
                .andExpect(status().isUnauthorized());

        verify(testCaseService, never()).createTestCase(any(), any());
        verify(testCaseService, never()).updateTestCase(any(), any(), any());
        verify(testCaseService, never()).deleteTestCase(any(), any());
    }

    // =========================================================================
    // 9. STUDENT GET returns 403
    // =========================================================================
    @Test
    @DisplayName("9. STUDENT GET requests return HTTP 403 Forbidden")
    void studentGetReturns403() throws Exception {
        mockMvc.perform(get("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/problems/100/test-cases/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        verify(testCaseService, never()).getTestCasesByProblemId(any());
        verify(testCaseService, never()).getTestCaseById(any(), any());
    }

    // =========================================================================
    // 10. STUDENT POST/PUT/DELETE returns 403
    // =========================================================================
    @Test
    @DisplayName("10. STUDENT mutation requests (POST, PUT, DELETE) return HTTP 403 Forbidden")
    void studentMutationsReturn403() throws Exception {
        String jsonBody = createValidTestCaseJson("1 2", "3", false, 0);

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/admin/problems/100/test-cases/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/problems/100/test-cases/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        verify(testCaseService, never()).createTestCase(any(), any());
        verify(testCaseService, never()).updateTestCase(any(), any(), any());
        verify(testCaseService, never()).deleteTestCase(any(), any());
    }

    // =========================================================================
    // 11. Missing problem returns 404
    // =========================================================================
    @Test
    @DisplayName("11. Missing problem returns HTTP 404 Not Found")
    void missingProblemReturns404() throws Exception {
        Long nonExistentProblemId = 9999L;
        when(testCaseService.getTestCasesByProblemId(nonExistentProblemId))
                .thenThrow(new ProblemNotFoundException(nonExistentProblemId));

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases", nonExistentProblemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", containsString("Problem with ID 9999 was not found")));
    }

    // =========================================================================
    // 12. Missing test case returns 404
    // =========================================================================
    @Test
    @DisplayName("12. Missing test case returns HTTP 404 Not Found")
    void missingTestCaseReturns404() throws Exception {
        Long problemId = 100L;
        Long nonExistentTestCaseId = 9999L;
        when(testCaseService.getTestCaseById(problemId, nonExistentTestCaseId))
                .thenThrow(new TestCaseNotFoundException(nonExistentTestCaseId, problemId));

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, nonExistentTestCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", containsString("Test case with ID 9999 was not found for problem 100")));
    }

    // =========================================================================
    // 13. Test case belonging to another problem returns 404
    // =========================================================================
    @Test
    @DisplayName("13. Test case belonging to another problem returns HTTP 404 Not Found")
    void testCaseBelongingToAnotherProblemReturns404() throws Exception {
        Long problemId = 100L;
        Long foreignTestCaseId = 42L;
        when(testCaseService.getTestCaseById(problemId, foreignTestCaseId))
                .thenThrow(new TestCaseNotFoundException(foreignTestCaseId, problemId));

        mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, foreignTestCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("Test case with ID 42 was not found for problem 100")));

        // Also verify for delete
        doThrow(new TestCaseNotFoundException(foreignTestCaseId, problemId))
                .when(testCaseService).deleteTestCase(problemId, foreignTestCaseId);

        mockMvc.perform(delete("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, foreignTestCaseId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    // =========================================================================
    // 14. Invalid request body returns 400 (malformed JSON)
    // =========================================================================
    @Test
    @DisplayName("14. Malformed JSON request body returns HTTP 400 Bad Request")
    void malformedJsonReturns400() throws Exception {
        String invalidJson = "{ \"inputData\": \"1 2\", \"expectedOutput\": ";

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")));

        verify(testCaseService, never()).createTestCase(any(), any());
    }

    // =========================================================================
    // 15. Missing inputData returns 400
    // =========================================================================
    @Test
    @DisplayName("15. Missing (null) inputData returns HTTP 400 Bad Request")
    void missingInputDataReturns400() throws Exception {
        String jsonWithoutInput = """
            {
                "inputData": null,
                "expectedOutput": "3",
                "hidden": false,
                "sortOrder": 0
            }
            """;

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonWithoutInput))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Input data is required.")));

        verify(testCaseService, never()).createTestCase(any(), any());
    }

    @Test
    @DisplayName("15b. Empty string inputData is accepted for no-input problems")
    void emptyInputDataReturns201() throws Exception {
        TestCaseResponse created = new TestCaseResponse(50L, 100L, "", "Hello World", false, 0, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(100L), any(TestCaseRequest.class))).thenReturn(created);

        String jsonWithEmptyInput = """
            {
                "inputData": "",
                "expectedOutput": "Hello World",
                "hidden": false,
                "sortOrder": 0
            }
            """;

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonWithEmptyInput))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(50)))
                .andExpect(jsonPath("$.inputData", is("")))
                .andExpect(jsonPath("$.expectedOutput", is("Hello World")));

        verify(testCaseService).createTestCase(eq(100L), any(TestCaseRequest.class));
    }

    // =========================================================================
    // 16. Missing expectedOutput returns 400
    // =========================================================================
    @Test
    @DisplayName("16. Missing or blank expectedOutput returns HTTP 400 Bad Request")
    void missingExpectedOutputReturns400() throws Exception {
        String jsonWithoutOutput = """
            {
                "inputData": "1 2",
                "expectedOutput": "   ",
                "hidden": false,
                "sortOrder": 0
            }
            """;

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonWithoutOutput))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Expected output is required.")));

        verify(testCaseService, never()).createTestCase(any(), any());
    }

    // =========================================================================
    // 17. Missing hidden flag returns 400
    // =========================================================================
    @Test
    @DisplayName("17. Missing hidden flag returns HTTP 400 Bad Request")
    void missingHiddenFlagReturns400() throws Exception {
        String jsonWithoutHidden = """
            {
                "inputData": "1 2",
                "expectedOutput": "3",
                "sortOrder": 0
            }
            """;

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonWithoutHidden))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Hidden flag is required.")));

        verify(testCaseService, never()).createTestCase(any(), any());
    }

    // =========================================================================
    // 18. Negative sortOrder returns 400
    // =========================================================================
    @Test
    @DisplayName("18. Negative sortOrder returns HTTP 400 Bad Request")
    void negativeSortOrderReturns400() throws Exception {
        String jsonWithNegativeSortOrder = """
            {
                "inputData": "1 2",
                "expectedOutput": "3",
                "hidden": false,
                "sortOrder": -1
            }
            """;

        mockMvc.perform(post("/api/admin/problems/100/test-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonWithNegativeSortOrder))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Sort order must be greater than or equal to 0.")));

        verify(testCaseService, never()).createTestCase(any(), any());
    }

    // =========================================================================
    // 19. Duplicate/repeated operations do not cause unintended data changes (Idempotence)
    // =========================================================================
    @Test
    @DisplayName("19. Repeated operations exhibit idempotent behavior without unintended side-effects")
    void repeatedOperationsExhibitIdempotentBehavior() throws Exception {
        Long problemId = 100L;
        Long testCaseId = 10L;
        TestCaseResponse testCase = new TestCaseResponse(testCaseId, problemId, "1 2\n", "3\n", false, 0, LocalDateTime.now());
        when(testCaseService.getTestCaseById(problemId, testCaseId)).thenReturn(testCase);

        // Multiple successive GET requests return identical results safely
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(10)))
                    .andExpect(jsonPath("$.hidden", is(false)));
        }
        verify(testCaseService, times(3)).getTestCaseById(problemId, testCaseId);

        // Multiple successive identical PUT requests return the expected state
        when(testCaseService.updateTestCase(eq(problemId), eq(testCaseId), any(TestCaseRequest.class))).thenReturn(testCase);
        String jsonBody = createValidTestCaseJson("1 2\n", "3\n", false, 0);

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(put("/api/admin/problems/{problemId}/test-cases/{testCaseId}", problemId, testCaseId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(10)));
        }
        verify(testCaseService, times(2)).updateTestCase(eq(problemId), eq(testCaseId), any(TestCaseRequest.class));
    }

    // =========================================================================
    // 20. Multiline whitespace preservation check
    // =========================================================================
    @Test
    @DisplayName("20. Multiline test case data with leading/trailing spaces preserves exact whitespace")
    void multilineWhitespaceIsPreserved() throws Exception {
        Long problemId = 100L;
        Long testCaseId = 20L;
        String multilineInput = "3\n  10 20\n  30 40\n";
        String multilineOutput = "  30\n  70\n";

        TestCaseResponse response = new TestCaseResponse(testCaseId, problemId, multilineInput, multilineOutput, true, 4, LocalDateTime.now());
        when(testCaseService.createTestCase(eq(problemId), any(TestCaseRequest.class))).thenReturn(response);

        String jsonPayload = """
            {
                "inputData": "3\\n  10 20\\n  30 40\\n",
                "expectedOutput": "  30\\n  70\\n",
                "hidden": true,
                "sortOrder": 4
            }
            """;

        mockMvc.perform(post("/api/admin/problems/{problemId}/test-cases", problemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPayload))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/problems/100/test-cases/20"))
                .andExpect(jsonPath("$.inputData", is(multilineInput)))
                .andExpect(jsonPath("$.expectedOutput", is(multilineOutput)));
    }
}
