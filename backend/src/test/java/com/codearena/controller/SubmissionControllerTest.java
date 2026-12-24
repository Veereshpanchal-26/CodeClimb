package com.codearena.controller;

import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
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
    void missingSubmissionDetailsReturnNotFound() throws Exception {
        when(submissionService.getSubmission(31L, "student_one"))
                .thenThrow(new SubmissionNotFoundException(31L));

        mockMvc.perform(get("/api/submissions/31")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Submission with ID 31 was not found."));

        verify(submissionService).getSubmission(31L, "student_one");
    }
}
