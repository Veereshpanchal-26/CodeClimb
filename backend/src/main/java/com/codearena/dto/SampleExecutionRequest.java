package com.codearena.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for executing a student's code against a problem's visible sample test cases.
 * Endpoint: POST /api/problems/{id}/run-samples
 */
public class SampleExecutionRequest {

    @NotBlank(message = "Programming language is required.")
    private String language;

    @NotBlank(message = "Source code is required before running.")
    private String sourceCode;

    public SampleExecutionRequest() {
    }

    public SampleExecutionRequest(String language, String sourceCode) {
        this.language = language;
        this.sourceCode = sourceCode;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }
}
