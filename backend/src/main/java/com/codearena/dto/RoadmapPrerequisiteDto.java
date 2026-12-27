package com.codearena.dto;

public class RoadmapPrerequisiteDto {

    private final Long id;
    private final String topic;
    private final String title;
    private final boolean completed;

    public RoadmapPrerequisiteDto(Long id, String topic, String title, boolean completed) {
        this.id = id;
        this.topic = topic;
        this.title = title;
        this.completed = completed;
    }

    public Long getId() {
        return id;
    }

    public String getTopic() {
        return topic;
    }

    public String getTitle() {
        return title;
    }

    public boolean isCompleted() {
        return completed;
    }
}
