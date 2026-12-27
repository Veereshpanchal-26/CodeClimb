package com.codearena.dto;

import com.codearena.entity.TestCase;

/**
 * Student-safe DTO representing a visible sample test case.
 *
 * Strictly excludes the {@code hidden} flag and internal metadata.
 * Hidden test cases must NEVER be mapped to this DTO.
 */
public class SampleTestCaseResponse {

    private Long id;
    private Integer sortOrder;
    private String inputData;
    private String expectedOutput;

    public SampleTestCaseResponse() {
    }

    public SampleTestCaseResponse(Long id, Integer sortOrder, String inputData, String expectedOutput) {
        this.id = id;
        this.sortOrder = sortOrder;
        this.inputData = inputData;
        this.expectedOutput = expectedOutput;
    }

    public static SampleTestCaseResponse fromEntity(TestCase testCase) {
        if (testCase == null) {
            return null;
        }
        if (testCase.isHidden()) {
            throw new IllegalArgumentException("Hidden test cases must never be mapped to SampleTestCaseResponse.");
        }
        return new SampleTestCaseResponse(
                testCase.getId(),
                testCase.getSortOrder(),
                testCase.getInputData(),
                testCase.getExpectedOutput()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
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
}
