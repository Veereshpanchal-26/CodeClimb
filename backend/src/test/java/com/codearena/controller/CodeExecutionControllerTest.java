package com.codearena.controller;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ValidationException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.CodeExecutionService;
import com.codearena.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CodeExecutionController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!")
class CodeExecutionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CodeExecutionService codeExecutionService;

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
    void rejectsBlankSourceCodeWithStandardBadRequestBody() throws Exception {
        mockMvc.perform(post("/api/execute")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sourceCode":"  ","language":"java","stdin":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Source code is required before running."))
                .andExpect(jsonPath("$.path").value("/api/execute"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsMissingSourceCode() throws Exception {
        mockMvc.perform(post("/api/execute")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"language":"java","stdin":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Source code is required before running."));
    }

    @Test
    void rejectsUnsupportedLanguageWithBadRequest() throws Exception {
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenThrow(new ValidationException("Unsupported programming language \"ruby\"."));

        mockMvc.perform(post("/api/execute")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sourceCode":"puts 'hello'","language":"ruby","stdin":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Unsupported programming language \"ruby\"."));
    }

    @Test
    void rejectsMalformedJsonWithStandardBadRequestBody() throws Exception {
        mockMvc.perform(post("/api/execute")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Request body must be valid JSON with correctly typed fields."))
                .andExpect(jsonPath("$.path").value("/api/execute"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsUnreadableRequestFieldsWithBadRequest() throws Exception {
        mockMvc.perform(post("/api/execute")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sourceCode":{},"language":"java","stdin":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/execute"));
    }
}
