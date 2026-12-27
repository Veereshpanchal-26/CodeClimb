package com.codearena.dto;

import java.time.LocalDateTime;
import java.util.List;

public class RoadmapStepResponse {

    private final Long id;
    private final int stepOrder;
    private final int stageOrder;
    private final String stageTitle;
    private final String topic;
    private final String title;
    private final String description;
    private final String difficultyStage;
    private final String status;
    private final boolean unlocked;
    private final boolean completed;
    private final LocalDateTime completedAt;
    private final int solvedProblemCount;
    private final int totalProblemCount;
    private final List<RoadmapPrerequisiteDto> prerequisites;
    private final List<RoadmapProblemDto> relatedProblems;

    public RoadmapStepResponse(
            Long id,
            int stepOrder,
            int stageOrder,
            String stageTitle,
            String topic,
            String title,
            String description,
            String difficultyStage,
            String status,
            boolean unlocked,
            boolean completed,
            LocalDateTime completedAt,
            int solvedProblemCount,
            int totalProblemCount,
            List<RoadmapPrerequisiteDto> prerequisites,
            List<RoadmapProblemDto> relatedProblems
    ) {
        this.id = id;
        this.stepOrder = stepOrder;
        this.stageOrder = stageOrder;
        this.stageTitle = stageTitle;
        this.topic = topic;
        this.title = title;
        this.description = description;
        this.difficultyStage = difficultyStage;
        this.status = status;
        this.unlocked = unlocked;
        this.completed = completed;
        this.completedAt = completedAt;
        this.solvedProblemCount = solvedProblemCount;
        this.totalProblemCount = totalProblemCount;
        this.prerequisites = prerequisites;
        this.relatedProblems = relatedProblems;
    }

    public Long getId() {
        return id;
    }

    public int getStepOrder() {
        return stepOrder;
    }

    public int getStageOrder() {
        return stageOrder;
    }

    public String getStageTitle() {
        return stageTitle;
    }

    public String getTopic() {
        return topic;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getDifficultyStage() {
        return difficultyStage;
    }

    public String getStatus() {
        return status;
    }

    public boolean isUnlocked() {
        return unlocked;
    }

    public boolean isCompleted() {
        return completed;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public int getSolvedProblemCount() {
        return solvedProblemCount;
    }

    public int getTotalProblemCount() {
        return totalProblemCount;
    }

    public List<RoadmapPrerequisiteDto> getPrerequisites() {
        return prerequisites;
    }

    public List<RoadmapProblemDto> getRelatedProblems() {
        return relatedProblems;
    }
}
