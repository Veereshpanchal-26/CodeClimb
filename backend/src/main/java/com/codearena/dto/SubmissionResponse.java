package com.codearena.dto;

import java.time.LocalDateTime;

public class SubmissionResponse {

    private Long id;
    private Long problemId;
    private String language;
    private String status;
    private Integer totalTestCases;
    private Integer passedTestCases;
    private Long executionTimeMs;
    private Long memoryKb;
    private LocalDateTime submittedAt;
    private Integer failedTestCaseNumber;
    private Boolean failedTestCaseIsHidden;
    private String compileOutput;
    private String stderr;
    private String failedInput;
    private String failedExpectedOutput;
    private String failedActualOutput;
    private String diagnosticMessage;

    public SubmissionResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getTotalTestCases() {
        return totalTestCases;
    }

    public void setTotalTestCases(Integer totalTestCases) {
        this.totalTestCases = totalTestCases;
    }

    public Integer getPassedTestCases() {
        return passedTestCases;
    }

    public void setPassedTestCases(Integer passedTestCases) {
        this.passedTestCases = passedTestCases;
    }

    public Long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(Long executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public Long getMemoryKb() {
        return memoryKb;
    }

    public void setMemoryKb(Long memoryKb) {
        this.memoryKb = memoryKb;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Integer getFailedTestCaseNumber() {
        return failedTestCaseNumber;
    }

    public void setFailedTestCaseNumber(Integer failedTestCaseNumber) {
        this.failedTestCaseNumber = failedTestCaseNumber;
    }

    public Boolean getFailedTestCaseIsHidden() {
        return failedTestCaseIsHidden;
    }

    public void setFailedTestCaseIsHidden(Boolean failedTestCaseIsHidden) {
        this.failedTestCaseIsHidden = failedTestCaseIsHidden;
    }

    public String getCompileOutput() {
        return compileOutput;
    }

    public void setCompileOutput(String compileOutput) {
        this.compileOutput = compileOutput;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }

    public String getFailedInput() {
        return failedInput;
    }

    public void setFailedInput(String failedInput) {
        this.failedInput = failedInput;
    }

    public String getFailedExpectedOutput() {
        return failedExpectedOutput;
    }

    public void setFailedExpectedOutput(String failedExpectedOutput) {
        this.failedExpectedOutput = failedExpectedOutput;
    }

    public String getFailedActualOutput() {
        return failedActualOutput;
    }

    public void setFailedActualOutput(String failedActualOutput) {
        this.failedActualOutput = failedActualOutput;
    }

    public String getDiagnosticMessage() {
        return diagnosticMessage;
    }

    public void setDiagnosticMessage(String diagnosticMessage) {
        this.diagnosticMessage = diagnosticMessage;
    }
}
