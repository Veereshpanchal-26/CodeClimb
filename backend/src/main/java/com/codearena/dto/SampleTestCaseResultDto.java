package com.codearena.dto;

/**
 * Per-case execution result for a single visible sample test case.
 * Never represents or exposes hidden test cases.
 */
public class SampleTestCaseResultDto {

    private int caseNumber;
    private Integer sortOrder;
    private String status;
    private boolean passed;
    private String inputData;
    private String expectedOutput;
    private String actualOutput;
    private Long executionTimeMs;
    private Long memoryKb;
    private String stderr;

    public SampleTestCaseResultDto() {
    }

    public SampleTestCaseResultDto(
            int caseNumber,
            Integer sortOrder,
            String status,
            boolean passed,
            String inputData,
            String expectedOutput,
            String actualOutput,
            Long executionTimeMs,
            Long memoryKb,
            String stderr
    ) {
        this.caseNumber = caseNumber;
        this.sortOrder = sortOrder;
        this.status = status;
        this.passed = passed;
        this.inputData = inputData;
        this.expectedOutput = expectedOutput;
        this.actualOutput = actualOutput;
        this.executionTimeMs = executionTimeMs;
        this.memoryKb = memoryKb;
        this.stderr = stderr;
    }

    public int getCaseNumber() {
        return caseNumber;
    }

    public void setCaseNumber(int caseNumber) {
        this.caseNumber = caseNumber;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isPassed() {
        return passed;
    }

    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    public String getInputData() {
        return inputData;
    }

    public void setInputData(String inputData) {
        this.inputData = inputData;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public void setExpectedOutput(String expectedOutput) {
        this.expectedOutput = expectedOutput;
    }

    public String getActualOutput() {
        return actualOutput;
    }

    public void setActualOutput(String actualOutput) {
        this.actualOutput = actualOutput;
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

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }
}
