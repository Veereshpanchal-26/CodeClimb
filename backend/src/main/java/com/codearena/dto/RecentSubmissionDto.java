package com.codearena.dto;

import java.time.LocalDateTime;

/**
 * RecentSubmissionDto
 *
 * Represents an entry in the student's recent submission history for the dashboard.
 */
public class RecentSubmissionDto {

    private Long id;
    private Long problemId;
    private String problemTitle;
    private String difficulty;
    private String language;
    private String status;
    private Long executionTimeMs;
    private Long memoryKb;
    private LocalDateTime submittedAt;

    public RecentSubmissionDto() {
    }

    public RecentSubmissionDto(Long id, Long problemId, String problemTitle, String difficulty,
                               String language, String status, Long executionTimeMs,
                               Long memoryKb, LocalDateTime submittedAt) {
        this.id = id;
        this.problemId = problemId;
        this.problemTitle = problemTitle;
        this.difficulty = difficulty;
        this.language = language;
        this.status = status;
        this.executionTimeMs = executionTimeMs;
        this.memoryKb = memoryKb;
        this.submittedAt = submittedAt;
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

    public String getProblemTitle() {
        return problemTitle;
    }

    public void setProblemTitle(String problemTitle) {
        this.problemTitle = problemTitle;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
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
}
