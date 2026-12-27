package com.codearena.dto;

public class BookmarkStatusResponse {

    private Long problemId;
    private boolean bookmarked;

    public BookmarkStatusResponse() {
    }

    public BookmarkStatusResponse(Long problemId, boolean bookmarked) {
        this.problemId = problemId;
        this.bookmarked = bookmarked;
    }

    public Long getProblemId() {
        return problemId;
    }

    public boolean isBookmarked() {
        return bookmarked;
    }
}
