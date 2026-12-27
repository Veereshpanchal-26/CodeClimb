package com.codearena.dto;

public class RoadmapProblemDto {

    private final Long id;
    private final String title;
    private final String difficulty;
    private final boolean solved;

    public RoadmapProblemDto(Long id, String title, String difficulty, boolean solved) {
        this.id = id;
        this.title = title;
        this.difficulty = difficulty;
        this.solved = solved;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public boolean isSolved() {
        return solved;
    }
}
