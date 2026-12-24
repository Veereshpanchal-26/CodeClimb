package com.codearena.controller;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.service.CodeExecutionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CodeExecutionController
 *
 * Exposes the code execution REST API used by the coding workspace's Run button.
 * Base URL: /api/execute
 *
 * Requires a valid JWT Bearer token (enforced by Spring Security).
 */
@RestController
@RequestMapping("/api/execute")
public class CodeExecutionController {

    private final CodeExecutionService codeExecutionService;

    /**
     * Constructor injection of CodeExecutionService dependency.
     */
    public CodeExecutionController(CodeExecutionService codeExecutionService) {
        this.codeExecutionService = codeExecutionService;
    }

    /**
     * Compiles and runs the submitted source code with the provided stdin.
     *
     * Endpoint: POST /api/execute
     *
     * @param request JSON payload { sourceCode, language, stdin }
     * @return HTTP 200 OK with CodeExecutionResponse (stdout, stderr, compileOutput, status, time, memory)
     */
    @PostMapping
    public ResponseEntity<CodeExecutionResponse> executeCode(@Valid @RequestBody CodeExecutionRequest request) {
        return ResponseEntity.ok(codeExecutionService.execute(request));
    }
}
