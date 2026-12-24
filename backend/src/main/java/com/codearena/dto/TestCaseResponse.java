package com.codearena.dto;

import com.codearena.entity.TestCase;
import java.time.LocalDateTime;

/**
 * TestCaseResponse DTO
 * 
 * Response payload representing a test case on CodeClimb.
 * Intended strictly for administrative endpoints (/api/admin/**).
 * Never expose or return this DTO in student-facing APIs.
 */
public class TestCaseResponse {

    private Long id;
    private Long problemId;
    private String inputData;
    private String expectedOutput;
    private boolean hidden;
    private Integer sortOrder;
    private LocalDateTime createdAt;

    public TestCaseResponse() {
    }

    public TestCaseResponse(
            Long id,
            Long problemId,
            String inputData,
            String expectedOutput,
            boolean hidden,
            Integer sortOrder,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.problemId = problemId;
        this.inputData = inputData;
        this.expectedOutput = expectedOutput;
        this.hidden = hidden;
        this.sortOrder = sortOrder;
        this.createdAt = createdAt;
    }

    public static TestCaseResponse fromEntity(TestCase testCase) {
        if (testCase == null) {
            return null;
        }
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getProblemId(),
                testCase.getInputData(),
                testCase.getExpectedOutput(),
                testCase.isHidden(),
                testCase.getSortOrder(),
                testCase.getCreatedAt()
        );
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

    public boolean isHidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}

