package com.codearena.dto;

public class SubmissionDetailResponse extends SubmissionHistoryResponse {

    private String sourceCode;

    public SubmissionDetailResponse() {
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }
}
