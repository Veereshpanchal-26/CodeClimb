package com.codearena.controller;

import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.dto.SubmissionHistoryResponse;
import com.codearena.dto.SubmissionResponse;
import com.codearena.exception.SubmissionNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.SubmissionService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SubmissionController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class SubmissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private SubmissionService submissionService;

    private String studentToken;

    @BeforeEach
    void setUp() {
        var student = new User();
        student.setId(12L);
        student.setFullName("Test Student");
        student.setEmail("student@example.com");
        student.setUsername("student_one");
        student.setRole("STUDENT");
        studentToken = jwtService.generateToken(student);
    }

    @Test
    void historyEndpointUsesAuthenticatedPrincipal() throws Exception {
        when(submissionService.getSubmissionHistory("student_one")).thenReturn(List.of());

        mockMvc.perform(get("/api/submissions")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(submissionService).getSubmissionHistory("student_one");
    }

    @Test
    void historyEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/submissions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void historyEndpointIncludesDifficultyAndTopicFields() throws Exception {
        SubmissionHistoryResponse item = new SubmissionHistoryResponse();
        item.setId(31L);
        item.setProblemId(11L);
        item.setProblemTitle("Two Sum");
        item.setDifficulty("Medium");
        item.setTopic("Hashing");
        item.setLanguage("java");
        item.setStatus("ACCEPTED");
        item.setTotalTestCases(5);
        item.setPassedTestCases(5);
        when(submissionService.getSubmissionHistory("student_one")).thenReturn(List.of(item));

        mockMvc.perform(get("/api/submissions")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(31))
                .andExpect(jsonPath("$[0].problemTitle").value("Two Sum"))
                .andExpect(jsonPath("$[0].difficulty").value("Medium"))
                .andExpect(jsonPath("$[0].topic").value("Hashing"));

        verify(submissionService).getSubmissionHistory("student_one");
    }

    @Test
    void missingSubmissionDetailsReturnNotFound() throws Exception {
        when(submissionService.getSubmission(31L, "student_one"))
                .thenThrow(new SubmissionNotFoundException(31L));

        mockMvc.perform(get("/api/submissions/31")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Submission with ID 31 was not found."));

        verify(submissionService).getSubmission(31L, "student_one");
    }

    @Test
    void submitEndpointReturnsSafeHiddenFailureDiagnostics() throws Exception {
        SubmissionResponse hiddenFail = new SubmissionResponse();
        hiddenFail.setId(55L);
        hiddenFail.setProblemId(11L);
        hiddenFail.setLanguage("java");
        hiddenFail.setStatus("WRONG_ANSWER");
        hiddenFail.setTotalTestCases(5);
        hiddenFail.setPassedTestCases(2);
        hiddenFail.setFailedTestCaseNumber(3);
        hiddenFail.setFailedTestCaseIsHidden(true);
        hiddenFail.setDiagnosticMessage("Wrong answer on hidden test case 3.");

        when(submissionService.submit(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("student_one")))
                .thenReturn(hiddenFail);

        mockMvc.perform(post("/api/submissions")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problemId\":11,\"language\":\"java\",\"sourceCode\":\"class Solution {}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.status").value("WRONG_ANSWER"))
                .andExpect(jsonPath("$.failedTestCaseNumber").value(3))
                .andExpect(jsonPath("$.failedTestCaseIsHidden").value(true))
                .andExpect(jsonPath("$.diagnosticMessage").value("Wrong answer on hidden test case 3."))
                .andExpect(jsonPath("$.failedInput").doesNotExist())
                .andExpect(jsonPath("$.failedExpectedOutput").doesNotExist())
                .andExpect(jsonPath("$.failedActualOutput").doesNotExist())
                .andExpect(jsonPath("$.stderr").doesNotExist())
                .andExpect(jsonPath("$.compileOutput").doesNotExist());
    }
}
