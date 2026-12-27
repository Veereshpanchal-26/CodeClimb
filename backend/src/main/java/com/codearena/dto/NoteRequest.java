package com.codearena.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class NoteRequest {

    public static final int MAX_CONTENT_LENGTH = 20_000;

    @NotNull(message = "Note content is required.")
    @Size(max = MAX_CONTENT_LENGTH, message = "Note content must not exceed 20,000 characters.")
    private String content;

    public NoteRequest() {
    }

    public NoteRequest(String content) {
        this.content = content;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
