package com.codearena.service;

import com.codearena.client.HostedCodeExecutionClient;
import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodeExecutionServiceTest {

    @Mock
    private HostedCodeExecutionClient hostedClient;

    private CodeExecutionService service;

    @BeforeEach
    void setUp() {
        service = new CodeExecutionService(hostedClient, 65536, 16384);
    }

    @Test
    @DisplayName("Service delegates valid request to hosted client and returns response")
    void testValidExecutionDelegatesToHostedClient() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("Java");
        request.setSourceCode("class Solution {}");
        request.setStdin("1 2 3");

        CodeExecutionResponse mockResponse = new CodeExecutionResponse();
        mockResponse.setStatus("SUCCESS");
        mockResponse.setStdout("ok");
        mockResponse.setTime("10 ms");

        when(hostedClient.execute(eq("java"), eq("class Solution {}"), eq("1 2 3")))
                .thenReturn(mockResponse);

        CodeExecutionResponse response = service.execute(request);

        assertNotNull(response);
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("ok", response.getStdout());
        assertEquals("10 ms", response.getTime());
        verify(hostedClient).execute("java", "class Solution {}", "1 2 3");
    }

    @Test
    @DisplayName("Null request throws ValidationException")
    void testNullRequestThrows() {
        assertThrows(ValidationException.class, () -> service.execute(null));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Blank language throws ValidationException")
    void testBlankLanguageThrows() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("   ");
        request.setSourceCode("print(1)");

        assertThrows(ValidationException.class, () -> service.execute(request));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Unsupported language throws ValidationException without calling hosted client")
    void testUnsupportedLanguageThrows() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("rust");
        request.setSourceCode("fn main() {}");

        assertThrows(ValidationException.class, () -> service.execute(request));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Blank source code throws ValidationException")
    void testBlankSourceCodeThrows() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("python");
        request.setSourceCode("   ");

        assertThrows(ValidationException.class, () -> service.execute(request));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Oversized source code throws ValidationException")
    void testOversizedSourceCodeThrows() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("python");
        request.setSourceCode("a".repeat(70000));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.execute(request));
        assertTrue(ex.getMessage().contains("exceeds the 64 KB limit"));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Oversized stdin throws ValidationException")
    void testOversizedStdinThrows() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("python");
        request.setSourceCode("print(1)");
        request.setStdin("b".repeat(20000));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.execute(request));
        assertTrue(ex.getMessage().contains("exceeds the 16 KB limit"));
        verifyNoInteractions(hostedClient);
    }

    @Test
    @DisplayName("Provider error response propagates without local ProcessBuilder fallback")
    void testProviderErrorPropagatesWithoutFallback() {
        CodeExecutionRequest request = new CodeExecutionRequest();
        request.setLanguage("python");
        request.setSourceCode("print(1)");

        CodeExecutionResponse errorResponse = new CodeExecutionResponse();
        errorResponse.setStatus("INTERNAL_ERROR");
        errorResponse.setStderr("Provider unavailable.");

        when(hostedClient.execute(anyString(), anyString(), anyString()))
                .thenReturn(errorResponse);

        CodeExecutionResponse result = service.execute(request);

        assertEquals("INTERNAL_ERROR", result.getStatus());
        assertEquals("Provider unavailable.", result.getStderr());
    }
}

