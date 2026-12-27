package com.codearena.dto;

import com.codearena.entity.Problem;
import com.codearena.entity.StudentBookmark;
import java.time.LocalDateTime;

public class BookmarkResponse {

    private Long problemId;
    private String title;
    private String description;
    private String difficulty;
    private String topic;
    private LocalDateTime bookmarkedAt;

    public BookmarkResponse() {
    }

    public BookmarkResponse(
            Long problemId,
            String title,
            String description,
            String difficulty,
            String topic,
            LocalDateTime bookmarkedAt
    ) {
        this.problemId = problemId;
        this.title = title;
        this.description = description;
        this.difficulty = difficulty;
        this.topic = topic;
        this.bookmarkedAt = bookmarkedAt;
    }

    public static BookmarkResponse from(StudentBookmark bookmark, Problem problem) {
        String topic = (problem.getTopic() != null && !problem.getTopic().isBlank())
                ? problem.getTopic()
                : Problem.DEFAULT_TOPIC;
        String difficulty = problem.getDifficulty() != null
                ? problem.getDifficulty().getDisplayName()
                : null;
        return new BookmarkResponse(
                problem.getId(),
                problem.getTitle(),
                problem.getDescription(),
                difficulty,
                topic,
                bookmark.getCreatedAt()
        );
    }

    public Long getProblemId() {
        return problemId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public LocalDateTime getBookmarkedAt() {
        return bookmarkedAt;
    }
}
