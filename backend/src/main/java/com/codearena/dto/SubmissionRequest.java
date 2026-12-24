package com.codearena.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class SubmissionRequest {

    @NotNull(message = "Problem ID is required.")
    @Positive(message = "Problem ID must be a positive integer.")
    private Long problemId;

    @NotBlank(message = "Programming language is required.")
    @Size(max = 32, message = "Programming language must be 32 characters or fewer.")
    private String language;

    @NotBlank(message = "Source code is required.")
    private String sourceCode;

    public SubmissionRequest() {
    }

    public Long getProblemId() {
        return problemId;
    }

    public void setProblemId(Long problemId) {
        this.problemId = problemId;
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
