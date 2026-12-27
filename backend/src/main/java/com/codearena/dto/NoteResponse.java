package com.codearena.dto;

import com.codearena.entity.Problem;
import com.codearena.entity.StudentProblemNote;
import java.time.LocalDateTime;

/**
 * Private student note DTO (never exposes student IDs, emails, or entity internals).
 */
public class NoteResponse {

    private final Long problemId;
    private final String problemTitle;
    private final String difficulty;
    private final String topic;
    private final String content;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public NoteResponse(
            Long problemId,
            String problemTitle,
            String difficulty,
            String topic,
            String content,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this.problemId = problemId;
        this.problemTitle = problemTitle;
        this.difficulty = difficulty;
        this.topic = topic;
        this.content = content;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static NoteResponse from(StudentProblemNote note, Problem problem) {
        String topic = (problem.getTopic() != null && !problem.getTopic().isBlank())
                ? problem.getTopic()
                : Problem.DEFAULT_TOPIC;
        String difficulty = problem.getDifficulty() != null
                ? problem.getDifficulty().getDisplayName()
                : null;
        return new NoteResponse(
                problem.getId(),
                problem.getTitle(),
                difficulty,
                topic,
                note.getContent(),
                note.getCreatedAt(),
                note.getUpdatedAt()
        );
    }

    public Long getProblemId() {
        return problemId;
    }

    public String getProblemTitle() {
        return problemTitle;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
