package com.codearena.client;

import com.codearena.dto.CodeExecutionResponse;
import com.codearena.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import javax.net.ssl.SSLHandshakeException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HostedCodeExecutionClientTest {

    private static final String API_URL = "https://api.onlinecompiler.io/api/judge0";
    private static final String EXPECTED_ENDPOINT = "https://api.onlinecompiler.io/api/judge0/submissions?wait=true";
    private static final String TEST_API_KEY = "mock_secret_key_12345";

    private MockRestServiceServer mockServer;
    private HostedCodeExecutionClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        client = new HostedCodeExecutionClient(API_URL, TEST_API_KEY, restClient);
    }

    @Test
    @DisplayName("1. Successful Java execution uses language_id 91")
    void testSuccessfulJavaExecution() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", TEST_API_KEY))
                .andExpect(jsonPath("$.language_id").value(91))
                .andExpect(jsonPath("$.source_code").value("class Solution { public static void main(String[] args) {} }"))
                .andExpect(jsonPath("$.stdin").value("10 20"))
                .andRespond(withSuccess("""
                        {
                            "stdout": "30\\n",
                            "stderr": null,
                            "compile_output": null,
                            "time": "0.045",
                            "memory": 32768,
                            "status": {
                                "id": 3,
                                "description": "Accepted"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("java", "class Solution { public static void main(String[] args) {} }", "10 20");

        mockServer.verify();
        assertNotNull(response);
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("30\n", response.getStdout());
        assertEquals("", response.getStderr());
        assertEquals("45 ms", response.getTime());
        assertEquals(32768, response.getMemory());
    }

    @Test
    @DisplayName("2. Successful Python execution uses language_id 113")
    void testSuccessfulPythonExecution() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", TEST_API_KEY))
                .andExpect(jsonPath("$.language_id").value(113))
                .andExpect(jsonPath("$.source_code").value("print('Hello from Python')"))
                .andRespond(withSuccess("""
                        {
                            "stdout": "Hello from Python\\n",
                            "stderr": null,
                            "compile_output": null,
                            "time": "0.012",
                            "memory": 8192,
                            "status": {
                                "id": 3,
                                "description": "Accepted"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("python", "print('Hello from Python')", "");

        mockServer.verify();
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("Hello from Python\n", response.getStdout());
        assertEquals("12 ms", response.getTime());
        assertEquals(8192, response.getMemory());
    }

    @Test
    @DisplayName("3. Successful C execution uses language_id 103")
    void testSuccessfulCExecution() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.language_id").value(103))
                .andRespond(withSuccess("""
                        {
                            "stdout": "42\\n",
                            "stderr": null,
                            "time": "0.003",
                            "memory": 1024,
                            "status": { "id": 3, "description": "Accepted" }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("c", "int main() { printf(\"42\\n\"); return 0; }", "");

        mockServer.verify();
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("42\n", response.getStdout());
        assertEquals("3 ms", response.getTime());
    }

    @Test
    @DisplayName("4. Successful C++ execution uses language_id 105")
    void testSuccessfulCppExecution() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.language_id").value(105))
                .andRespond(withSuccess("""
                        {
                            "stdout": "cpp output\\n",
                            "stderr": null,
                            "time": "0.008",
                            "memory": 2048,
                            "status": { "id": 3, "description": "Accepted" }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("cpp", "#include <iostream>\nint main() { std::cout << \"cpp output\"; }", "");

        mockServer.verify();
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("cpp output\n", response.getStdout());
        assertEquals("8 ms", response.getTime());
    }

    @Test
    @DisplayName("5. Successful JavaScript execution uses language_id 102")
    void testSuccessfulJavaScriptExecution() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.language_id").value(102))
                .andRespond(withSuccess("""
                        {
                            "stdout": "js output\\n",
                            "stderr": null,
                            "time": "0.035",
                            "memory": 16384,
                            "status": { "id": 3, "description": "Accepted" }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("javascript", "console.log('js output');", "");

        mockServer.verify();
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("js output\n", response.getStdout());
        assertEquals("35 ms", response.getTime());
    }

    @Test
    @DisplayName("6. Compilation Error mapped to COMPILE_ERROR")
    void testCompilationErrorMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                            "stdout": null,
                            "stderr": null,
                            "compile_output": "Main.java:2: error: ';' expected\\n    int a = 5\\n             ^",
                            "time": null,
                            "memory": null,
                            "status": {
                                "id": 6,
                                "description": "Compilation Error"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("java", "class Main { int a = 5 }", "");

        mockServer.verify();
        assertEquals("COMPILE_ERROR", response.getStatus());
        assertTrue(response.getCompileOutput().contains("error: ';' expected"));
        assertEquals("0 ms", response.getTime());
    }

    @Test
    @DisplayName("6b. Provider compile_output is never incorrectly classified as runtime error")
    void testCompileOutputWithNonStandardStatusIsStillCompileError() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                            "stdout": null,
                            "stderr": "Compilation failed",
                            "compile_output": "SyntaxError: Unexpected token",
                            "time": null,
                            "memory": null,
                            "status": {
                                "id": 11,
                                "description": "Runtime Error (NZEC)"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("javascript", "function () {", "");

        mockServer.verify();
        assertEquals("COMPILE_ERROR", response.getStatus());
        assertTrue(response.getCompileOutput().contains("SyntaxError"));
    }

    @Test
    @DisplayName("7. Runtime Error mapped to RUNTIME_ERROR")
    void testRuntimeErrorMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                            "stdout": null,
                            "stderr": "Exception in thread \\"main\\" java.lang.ArithmeticException: / by zero",
                            "compile_output": null,
                            "time": "0.015",
                            "memory": 12000,
                            "status": {
                                "id": 11,
                                "description": "Runtime Error (NZEC)"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("java", "class Main { public static void main(String[] a){ int x = 1/0; } }", "");

        mockServer.verify();
        assertEquals("RUNTIME_ERROR", response.getStatus());
        assertTrue(response.getStderr().contains("ArithmeticException"));
        assertEquals("15 ms", response.getTime());
    }

    @Test
    @DisplayName("8. Time Limit Exceeded mapped to TIME_LIMIT_EXCEEDED")
    void testTimeLimitExceededMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                            "stdout": null,
                            "stderr": null,
                            "compile_output": null,
                            "time": "2.001",
                            "memory": 15000,
                            "status": {
                                "id": 5,
                                "description": "Time Limit Exceeded"
                            }
                        }
                        """, MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("python", "while True: pass", "");

        mockServer.verify();
        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
        assertEquals("2001 ms", response.getTime());
    }

    @Test
    @DisplayName("9. HTTP 429 Rate Limit mapped to SERVER_BUSY")
    void testHttp429RateLimitMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        CodeExecutionResponse response = client.execute("python", "print(1)", "");

        mockServer.verify();
        assertEquals("SERVER_BUSY", response.getStatus());
        assertTrue(response.getStderr().contains("rate limits"));
    }

    @Test
    @DisplayName("10. Provider timeout mapped to TIME_LIMIT_EXCEEDED")
    void testProviderTimeoutMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        CodeExecutionResponse response = client.execute("python", "print(1)", "");

        mockServer.verify();
        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
        assertTrue(response.getStderr().contains("timed out"));
    }

    @Test
    @DisplayName("11. Provider 5xx error mapped to INTERNAL_ERROR")
    void testProvider5xxErrorMapping() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        CodeExecutionResponse response = client.execute("python", "print(1)", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertTrue(response.getStderr().contains("temporarily unavailable"));
    }

    @Test
    @DisplayName("12. Missing API key fails closed with clear error and NO outbound network call")
    void testMissingApiKeyFailsClosedWithoutNetworkCall() {
        RestClient.Builder builder = RestClient.builder();
        RestClient restClient = builder.build();
        HostedCodeExecutionClient unconfiguredClient = new HostedCodeExecutionClient(API_URL, "", restClient);

        // No server mock expectations set; any network call would fail test
        CodeExecutionResponse response = unconfiguredClient.execute("python", "print(1)", "");

        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertTrue(response.getStderr().contains("currently unavailable"));
        assertFalse(response.getStderr().contains("CODE_EXECUTION_API_KEY"));
        assertEquals("0 ms", response.getTime());
    }

    @Test
    @DisplayName("13. Invalid or empty provider response handled safely")
    void testInvalidProviderResponseHandledSafely() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        CodeExecutionResponse response = client.execute("python", "print(1)", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
    }

    @Test
    @DisplayName("14. Unsupported language throws ValidationException without calling provider")
    void testUnsupportedLanguageThrowsValidationException() {
        assertThrows(ValidationException.class, () -> client.execute("ruby", "puts 1", ""));
    }

    @Test
    @DisplayName("15. HttpConnectTimeoutException mapped to TIME_LIMIT_EXCEEDED")
    void testHttpConnectTimeoutMappedToTimeLimitExceeded() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new HttpConnectTimeoutException("HTTP connect timed out")));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
        assertEquals("Execution exceeded the time limit or the connection timed out.", response.getStderr());
    }

    @Test
    @DisplayName("16. HttpTimeoutException mapped to TIME_LIMIT_EXCEEDED")
    void testHttpTimeoutExceptionMappedToTimeLimitExceeded() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new HttpTimeoutException("request timed out")));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
    }

    @Test
    @DisplayName("17. Nested SocketTimeoutException in cause chain mapped to TIME_LIMIT_EXCEEDED")
    void testNestedSocketTimeoutMappedToTimeLimitExceeded() {
        IOException nested = new IOException("wrapper error", new SocketTimeoutException("read timed out"));
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(nested));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
    }

    @Test
    @DisplayName("18. ConnectException with null message mapped to INTERNAL_ERROR (not TLE)")
    void testConnectExceptionWithNullMessageMappedToInternalError() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new ConnectException()));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertEquals("Unable to reach the code execution service. Please try again.", response.getStderr());
    }

    @Test
    @DisplayName("19. DNS UnknownHostException mapped to INTERNAL_ERROR (not TLE)")
    void testDnsFailureMappedToInternalError() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new UnknownHostException("api.onlinecompiler.io")));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertEquals("Unable to reach the code execution service. Please try again.", response.getStderr());
    }

    @Test
    @DisplayName("20. Nested UnresolvedAddressException mapped to INTERNAL_ERROR (not TLE)")
    void testUnresolvedAddressMappedToInternalError() {
        IOException wrapper = new IOException("connect failed", new UnresolvedAddressException());
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(wrapper));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertEquals("Unable to reach the code execution service. Please try again.", response.getStderr());
    }

    @Test
    @DisplayName("21. SSLHandshakeException mapped to INTERNAL_ERROR (not TLE)")
    void testSslFailureMappedToInternalError() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new SSLHandshakeException("handshake failed")));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertEquals("Unable to reach the code execution service. Please try again.", response.getStderr());
    }

    @Test
    @DisplayName("22. SocketException reset mapped to INTERNAL_ERROR (not TLE)")
    void testSocketResetMappedToInternalError() {
        mockServer.expect(ExpectedCount.once(), requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new SocketException("Connection reset")));

        CodeExecutionResponse response = client.execute("java", "class Solution {}", "");

        mockServer.verify();
        assertEquals("INTERNAL_ERROR", response.getStatus());
        assertEquals("Unable to reach the code execution service. Please try again.", response.getStderr());
    }
}
