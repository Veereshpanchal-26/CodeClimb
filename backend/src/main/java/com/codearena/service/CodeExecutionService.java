package com.codearena.service;

import com.codearena.client.HostedCodeExecutionClient;
import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * CodeExecutionService
 *
 * Validates student-submitted source code and delegates execution to the
 * hosted OnlineCompiler Judge0-compatible API via HostedCodeExecutionClient.
 *
 * Architecture & Security Guarantees:
 * - Request validation: language whitelist, byte bounds on source and stdin.
 * - Hosted execution: student code executes entirely within the hosted sandbox.
 * - ZERO Local Fallback: Under NO circumstance does this service fall back to local
 *   ProcessBuilder or host OS execution if the hosted provider fails or is unconfigured.
 */
@Service
public class CodeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CodeExecutionService.class);

    public static final Set<String> SUPPORTED_LANGUAGES = Set.of("java", "python", "c", "cpp", "javascript");

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_COMPILE_ERROR = "COMPILE_ERROR";
    public static final String STATUS_RUNTIME_ERROR = "RUNTIME_ERROR";
    public static final String STATUS_TIME_LIMIT_EXCEEDED = "TIME_LIMIT_EXCEEDED";
    public static final String STATUS_SERVER_BUSY = "SERVER_BUSY";
    public static final String STATUS_INTERNAL_ERROR = "INTERNAL_ERROR";
    public static final String STATUS_TOOLCHAIN_MISSING = "TOOLCHAIN_MISSING";

    private final HostedCodeExecutionClient hostedClient;
    private final int maxSourceBytes;
    private final int maxStdinBytes;

    public CodeExecutionService(
            HostedCodeExecutionClient hostedClient,
            @Value("${codeclimb.execution.max-source-bytes:65536}") int maxSourceBytes,
            @Value("${codeclimb.execution.max-stdin-bytes:16384}") int maxStdinBytes
    ) {
        this.hostedClient = hostedClient;
        this.maxSourceBytes = maxSourceBytes;
        this.maxStdinBytes = maxStdinBytes;
    }

    /**
     * Validates student execution request and dispatches to the hosted execution provider.
     *
     * @param request { sourceCode, language, stdin }
     * @return CodeExecutionResponse with status, stdout, stderr, compileOutput, time and memory.
     * @throws ValidationException when the language is unsupported or limits are exceeded.
     */
    public CodeExecutionResponse execute(CodeExecutionRequest request) {
        if (request == null) {
            throw new ValidationException("Execution request is required.");
        }
        String language = normalizeLanguage(request);
        String sourceCode = requireSource(request);
        String stdin = normalizeStdin(request);

        // Delegate execution exclusively to the hosted API client.
        // There is strictly NO fallback to local process execution.
        return hostedClient.execute(language, sourceCode, stdin);
    }

    private String normalizeLanguage(CodeExecutionRequest request) {
        String language = request.getLanguage();
        if (language == null || language.isBlank()) {
            throw new ValidationException("Programming language is required.");
        }
        String normalized = language.trim().toLowerCase(Locale.ROOT);
        if (!SUPPORTED_LANGUAGES.contains(normalized)) {
            throw new ValidationException("Unsupported programming language \"" + language.trim()
                    + "\". Supported languages: java, python, c, cpp, javascript.");
        }
        return normalized;
    }

    private String requireSource(CodeExecutionRequest request) {
        String sourceCode = request.getSourceCode();
        if (sourceCode == null || sourceCode.isBlank()) {
            throw new ValidationException("Source code is required before running.");
        }
        if (sourceCode.getBytes(StandardCharsets.UTF_8).length > maxSourceBytes) {
            throw new ValidationException("Source code exceeds the " + (maxSourceBytes / 1024) + " KB limit.");
        }
        return sourceCode;
    }

    private String normalizeStdin(CodeExecutionRequest request) {
        String stdin = request.getStdin();
        if (stdin == null || stdin.isEmpty()) {
            return "";
        }
        if (stdin.getBytes(StandardCharsets.UTF_8).length > maxStdinBytes) {
            throw new ValidationException("Program input exceeds the " + (maxStdinBytes / 1024) + " KB limit.");
        }
        return stdin;
    }
}
