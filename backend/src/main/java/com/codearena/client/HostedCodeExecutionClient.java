package com.codearena.client;

import com.codearena.dto.CodeExecutionResponse;
import com.codearena.exception.ValidationException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * HostedCodeExecutionClient
 *
 * Dispatches code execution requests to OnlineCompiler.io's hosted Judge0-compatible API.
 * Uses POST /submissions?wait=true with synchronous result waiting.
 *
 * Security & Reliability Guarantees:
 * - Credentials are read strictly from backend environment variable CODE_EXECUTION_API_KEY.
 * - API keys are NEVER logged or exposed to client responses or exceptions.
 * - If the API key is missing or the provider fails, fails closed immediately.
 * - Under NO circumstances is there a fallback to host OS ProcessBuilder execution.
 */
@Component
public class HostedCodeExecutionClient {

    private static final Logger log = LoggerFactory.getLogger(HostedCodeExecutionClient.class);

    public static final String DEFAULT_API_URL = "https://api.onlinecompiler.io/api/judge0";
    public static final String SUBMISSIONS_ENDPOINT = "/submissions?wait=true";

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_COMPILE_ERROR = "COMPILE_ERROR";
    public static final String STATUS_RUNTIME_ERROR = "RUNTIME_ERROR";
    public static final String STATUS_TIME_LIMIT_EXCEEDED = "TIME_LIMIT_EXCEEDED";
    public static final String STATUS_SERVER_BUSY = "SERVER_BUSY";
    public static final String STATUS_INTERNAL_ERROR = "INTERNAL_ERROR";

    /**
     * Official Judge0-compatible language ID mappings:
     * Java: 91, Python: 113, C: 103, C++: 105, JavaScript: 102
     */
    public static final Map<String, Integer> LANGUAGE_ID_MAP = Map.of(
            "java", 91,
            "python", 113,
            "c", 103,
            "cpp", 105,
            "javascript", 102
    );

    private final String apiUrl;
    private final String apiKey;
    private final RestClient restClient;

    @org.springframework.beans.factory.annotation.Autowired
    public HostedCodeExecutionClient(
            @Value("${codeclimb.execution.hosted.api-url:https://api.onlinecompiler.io/api/judge0}") String apiUrl,
            @Value("${codeclimb.execution.hosted.api-key:}") String apiKey,
            @Value("${codeclimb.execution.hosted.connect-timeout-seconds:5}") long connectTimeoutSeconds,
            @Value("${codeclimb.execution.hosted.read-timeout-seconds:15}") long readTimeoutSeconds,
            RestClient.Builder restClientBuilder
    ) {
        this.apiUrl = normalizeApiUrl(apiUrl);
        this.apiKey = apiKey != null ? apiKey.trim() : "";

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(Math.max(1, connectTimeoutSeconds)))
                        .build()
        );
        requestFactory.setReadTimeout(Duration.ofSeconds(Math.max(1, readTimeoutSeconds)));

        this.restClient = restClientBuilder
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * Package-private constructor for automated unit testing with mock RestClient.
     */
    HostedCodeExecutionClient(String apiUrl, String apiKey, RestClient restClient) {
        this.apiUrl = normalizeApiUrl(apiUrl);
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.restClient = restClient;
    }

    /**
     * Executes the student source code against the hosted Judge0-compatible API.
     *
     * @param language normalized CodeClimb language name (java, python, c, cpp, javascript)
     * @param sourceCode student source code
     * @param stdin program input
     * @return CodeExecutionResponse conforming to CodeClimb's API contract
     */
    public CodeExecutionResponse execute(String language, String sourceCode, String stdin) {
        // 1. Fail-closed check: API key must be configured
        if (apiKey.isEmpty()) {
            log.error("Hosted code execution failed: CODE_EXECUTION_API_KEY environment variable is not configured.");
            return buildResponse(
                    STATUS_INTERNAL_ERROR,
                    "",
                    "Code execution service is not configured. Missing CODE_EXECUTION_API_KEY.",
                    null,
                    "0 ms",
                    null
            );
        }

        // 2. Map language to Judge0 language ID
        Integer languageId = LANGUAGE_ID_MAP.get(language != null ? language.toLowerCase(Locale.ROOT) : "");
        if (languageId == null) {
            throw new ValidationException("Unsupported programming language \"" + language
                    + "\". Supported languages: java, python, c, cpp, javascript.");
        }

        Judge0Request requestPayload = new Judge0Request(languageId, sourceCode, stdin != null ? stdin : "");
        String targetUrl = apiUrl + SUBMISSIONS_ENDPOINT;

        try {
            Judge0Response response = restClient.post()
                    .uri(targetUrl)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .header(HttpHeaders.AUTHORIZATION, apiKey)
                    .body(requestPayload)
                    .retrieve()
                    .body(Judge0Response.class);

            if (response == null) {
                log.error("Hosted execution provider returned an empty body.");
                return buildResponse(
                        STATUS_INTERNAL_ERROR,
                        "",
                        "The execution service returned an empty response from provider.",
                        null,
                        "0 ms",
                        null
                );
            }

            return mapJudge0Response(response);

        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == 429) {
                log.warn("Hosted execution provider returned HTTP 429 (Rate Limit Exceeded).");
                return buildResponse(
                        STATUS_SERVER_BUSY,
                        "",
                        "The code execution service is currently experiencing high load or rate limits. Please try again shortly.",
                        null,
                        "0 ms",
                        null
                );
            }
            log.error("Hosted execution provider rejected request with HTTP {}.", ex.getStatusCode().value());
            return buildResponse(
                    STATUS_INTERNAL_ERROR,
                    "",
                    "The code execution provider rejected the request. Please verify your code and input.",
                    null,
                    "0 ms",
                    null
            );

        } catch (HttpServerErrorException ex) {
            log.error("Hosted execution provider returned HTTP {}.", ex.getStatusCode().value());
            return buildResponse(
                    STATUS_INTERNAL_ERROR,
                    "",
                    "The code execution provider is temporarily unavailable (HTTP " + ex.getStatusCode().value() + "). Please try again later.",
                    null,
                    "0 ms",
                    null
            );

        } catch (ResourceAccessException ex) {
            String causeSummary = describeCauseChain(ex);
            if (isTimeoutException(ex)) {
                log.error("Hosted execution request timed out (type={}, {}): {}",
                        ex.getClass().getSimpleName(), causeSummary, ex.getMessage());
                return buildResponse(
                        STATUS_TIME_LIMIT_EXCEEDED,
                        "",
                        "Execution exceeded the time limit or the connection timed out.",
                        null,
                        "0 ms",
                        null
                );
            }
            log.error("Hosted execution network/infrastructure error (type={}, {}): {}",
                    ex.getClass().getSimpleName(), causeSummary, ex.getMessage());
            return buildResponse(
                    STATUS_INTERNAL_ERROR,
                    "",
                    "Unable to reach the code execution service. Please try again.",
                    null,
                    "0 ms",
                    null
            );

        } catch (Exception ex) {
            log.error("Unexpected error communicating with hosted code execution provider: {}", ex.getMessage());
            return buildResponse(
                    STATUS_INTERNAL_ERROR,
                    "",
                    "An unexpected error occurred while communicating with the code execution provider.",
                    null,
                    "0 ms",
                    null
            );
        }
    }

    /**
     * Maps Judge0 response fields into CodeClimb's CodeExecutionResponse contract.
     */
    private CodeExecutionResponse mapJudge0Response(Judge0Response judge0) {
        String stdout = normalizeLineSeparators(judge0.getStdout());
        String stderr = normalizeLineSeparators(judge0.getStderr());
        String compileOutput = normalizeLineSeparators(judge0.getCompileOutput());
        String time = formatRuntimeMillis(judge0.getTime());
        Integer memory = judge0.getMemory();

        int statusId = (judge0.getStatus() != null) ? judge0.getStatus().getId() : 0;
        String statusDescription = (judge0.getStatus() != null && judge0.getStatus().getDescription() != null)
                ? judge0.getStatus().getDescription()
                : "";

        String mappedStatus;

        // Compilation Error check: Either status.id == 6 OR non-empty compile_output
        // Crucial requirement: Never classify a compilation error as runtime error when compile_output is supplied.
        if (statusId == 6 || (!compileOutput.isEmpty() && statusId != 3)) {
            mappedStatus = STATUS_COMPILE_ERROR;
            if (compileOutput.isEmpty() && !stderr.isEmpty()) {
                compileOutput = stderr;
            }
        } else if (statusId == 3) {
            mappedStatus = STATUS_SUCCESS;
        } else if (statusId == 5) {
            mappedStatus = STATUS_TIME_LIMIT_EXCEEDED;
            if (stderr.isEmpty()) {
                stderr = "Time limit exceeded.";
            }
        } else if (statusId >= 7 && statusId <= 12) {
            mappedStatus = STATUS_RUNTIME_ERROR;
            if (stderr.isEmpty() && !statusDescription.isEmpty()) {
                stderr = statusDescription;
            }
        } else if (statusId == 13 || statusId == 14) {
            mappedStatus = STATUS_INTERNAL_ERROR;
            if (stderr.isEmpty() && !statusDescription.isEmpty()) {
                stderr = statusDescription;
            }
        } else if (statusId == 4) {
            // Wrong Answer (only when expected_output is provided to Judge0)
            mappedStatus = "WRONG_ANSWER";
        } else {
            log.warn("Unrecognized Judge0 status ID: {} ({})", statusId, statusDescription);
            mappedStatus = STATUS_INTERNAL_ERROR;
            if (stderr.isEmpty()) {
                stderr = !statusDescription.isEmpty() ? statusDescription : "Unknown execution status returned by provider.";
            }
        }

        return buildResponse(mappedStatus, stdout, stderr, compileOutput, time, memory);
    }

    private CodeExecutionResponse buildResponse(
            String status, String stdout, String stderr, String compileOutput, String time, Integer memory
    ) {
        CodeExecutionResponse response = new CodeExecutionResponse();
        response.setStatus(status);
        response.setStdout(normalizeLineSeparators(stdout));
        response.setStderr(normalizeLineSeparators(stderr));
        response.setCompileOutput(normalizeLineSeparators(compileOutput));
        response.setTime(time);
        response.setMemory(memory);
        return response;
    }

    private String formatRuntimeMillis(String timeStr) {
        if (timeStr == null || timeStr.isBlank()) {
            return "0 ms";
        }
        try {
            double seconds = Double.parseDouble(timeStr.trim());
            long millis = Math.max(0, Math.round(seconds * 1000.0));
            return millis + " ms";
        } catch (NumberFormatException ex) {
            return "0 ms";
        }
    }

    private String normalizeLineSeparators(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    private static boolean isTimeoutException(Throwable throwable) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = throwable;
        while (current != null && visited.add(current)) {
            if (current instanceof SocketTimeoutException
                    || current instanceof HttpTimeoutException
                    || current instanceof TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static String describeCauseChain(Throwable throwable) {
        Throwable directCause = throwable != null ? throwable.getCause() : null;
        if (directCause == null) {
            return "cause=none";
        }
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable rootCause = directCause;
        while (rootCause.getCause() != null && visited.add(rootCause)) {
            rootCause = rootCause.getCause();
        }
        if (rootCause == directCause) {
            return "cause=" + directCause.getClass().getName();
        }
        return "cause=" + directCause.getClass().getName()
                + ", rootCause=" + rootCause.getClass().getName();
    }

    private static String normalizeApiUrl(String url) {
        if (url == null || url.isBlank()) {
            return DEFAULT_API_URL;
        }
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    // =========================================================================
    // Judge0 JSON DTOs
    // =========================================================================

    public record Judge0Request(
            @JsonProperty("language_id") int languageId,
            @JsonProperty("source_code") String sourceCode,
            @JsonProperty("stdin") String stdin
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Judge0Response {
        private String stdout;
        private String stderr;

        @JsonProperty("compile_output")
        private String compileOutput;

        private String time;
        private Integer memory;
        private Judge0Status status;

        public Judge0Response() {}

        public String getStdout() {
            return stdout;
        }

        public void setStdout(String stdout) {
            this.stdout = stdout;
        }

        public String getStderr() {
            return stderr;
        }

        public void setStderr(String stderr) {
            this.stderr = stderr;
        }

        public String getCompileOutput() {
            return compileOutput;
        }

        public void setCompileOutput(String compileOutput) {
            this.compileOutput = compileOutput;
        }

        public String getTime() {
            return time;
        }

        public void setTime(String time) {
            this.time = time;
        }

        public Integer getMemory() {
            return memory;
        }

        public void setMemory(Integer memory) {
            this.memory = memory;
        }

        public Judge0Status getStatus() {
            return status;
        }

        public void setStatus(Judge0Status status) {
            this.status = status;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Judge0Status {
        private int id;
        private String description;

        public Judge0Status() {}

        public Judge0Status(int id, String description) {
            this.id = id;
            this.description = description;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }
    }
}
