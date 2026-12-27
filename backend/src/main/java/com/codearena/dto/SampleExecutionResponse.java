package com.codearena.dto;

import java.util.List;

/**
 * Aggregated result from executing a student's code against a problem's visible sample test cases.
 *
 * When a short-circuit failure (COMPILE_ERROR, SERVER_BUSY, INTERNAL_ERROR, TOOLCHAIN_MISSING) occurs,
 * {@code evaluatedCount} indicates how many sample cases ran before stopping, {@code totalCount} is
 * the total number of visible samples for the problem, and {@code cases} contains only evaluated cases
 * (skipped cases = totalCount - evaluatedCount).
 */
public class SampleExecutionResponse {

    private String overallStatus;
    private int passedCount;
    private int totalCount;
    private int evaluatedCount;
    private String compileOutput;
    private String diagnosticMessage;
    private List<SampleTestCaseResultDto> cases;

    public SampleExecutionResponse() {
    }

    public SampleExecutionResponse(
            String overallStatus,
            int passedCount,
            int totalCount,
            int evaluatedCount,
            String compileOutput,
            String diagnosticMessage,
            List<SampleTestCaseResultDto> cases
    ) {
        this.overallStatus = overallStatus;
        this.passedCount = passedCount;
        this.totalCount = totalCount;
        this.evaluatedCount = evaluatedCount;
        this.compileOutput = compileOutput;
        this.diagnosticMessage = diagnosticMessage;
        this.cases = cases;
    }

    public String getOverallStatus() {
        return overallStatus;
    }

    public void setOverallStatus(String overallStatus) {
        this.overallStatus = overallStatus;
    }

    public int getPassedCount() {
        return passedCount;
    }

    public void setPassedCount(int passedCount) {
        this.passedCount = passedCount;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public int getEvaluatedCount() {
        return evaluatedCount;
    }

    public void setEvaluatedCount(int evaluatedCount) {
        this.evaluatedCount = evaluatedCount;
    }

    public String getCompileOutput() {
        return compileOutput;
    }

    public void setCompileOutput(String compileOutput) {
        this.compileOutput = compileOutput;
    }

    public String getDiagnosticMessage() {
        return diagnosticMessage;
    }

    public void setDiagnosticMessage(String diagnosticMessage) {
        this.diagnosticMessage = diagnosticMessage;
    }

    public List<SampleTestCaseResultDto> getCases() {
        return cases;
    }

    public void setCases(List<SampleTestCaseResultDto> cases) {
        this.cases = cases;
    }
}
