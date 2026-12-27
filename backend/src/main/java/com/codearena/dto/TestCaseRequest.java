package com.codearena.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * TestCaseRequest DTO
 * 
 * Encapsulates the payload for creating and updating test cases in CodeClimb.
 * 
 * Enforces validation rules matching the database schema and domain requirements:
 * 1. inputData must not be null (empty string is allowed for no-input problems such as Hello World).
 * 2. expectedOutput must not be null or blank.
 * 3. hidden must be a required Boolean so the administrator explicitly specifies Sample or Hidden.
 * 4. sortOrder must be a non-negative integer (greater than or equal to 0).
 * 5. Multiline input and expected output are preserved exactly without trimming or altering meaningful whitespace.
 * 6. Internal database fields (id, problemId, createdAt) are not exposed in this request DTO.
 */
public class TestCaseRequest {

    @NotNull(message = "Input data is required.")
    private String inputData;

    @NotBlank(message = "Expected output is required.")
    private String expectedOutput;

    @NotNull(message = "Hidden flag is required.")
    private Boolean hidden;

    @NotNull(message = "Sort order is required.")
    @Min(value = 0, message = "Sort order must be greater than or equal to 0.")
    private Integer sortOrder;

    public TestCaseRequest() {
    }

    public TestCaseRequest(String inputData, String expectedOutput, Boolean hidden, Integer sortOrder) {
        this.inputData = inputData;
        this.expectedOutput = expectedOutput;
        this.hidden = hidden;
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

    public Boolean getHidden() {
        return hidden;
    }

    public Boolean isHidden() {
        return hidden;
    }

    public void setHidden(Boolean hidden) {
        this.hidden = hidden;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}

