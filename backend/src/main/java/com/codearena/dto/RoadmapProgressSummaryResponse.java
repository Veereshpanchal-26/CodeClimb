package com.codearena.dto;

import java.util.List;

public class RoadmapProgressSummaryResponse {

    private final int totalSteps;
    private final int completedSteps;
    private final int inProgressSteps;
    private final int remainingSteps;
    private final int lockedSteps;
    private final double completionPercentage;
    private final List<Long> completedStepIds;
    private final Long nextRecommendedStepId;

    public RoadmapProgressSummaryResponse(
            int totalSteps,
            int completedSteps,
            int inProgressSteps,
            int remainingSteps,
            int lockedSteps,
            double completionPercentage,
            List<Long> completedStepIds,
            Long nextRecommendedStepId
    ) {
        this.totalSteps = totalSteps;
        this.completedSteps = completedSteps;
        this.inProgressSteps = inProgressSteps;
        this.remainingSteps = remainingSteps;
        this.lockedSteps = lockedSteps;
        this.completionPercentage = completionPercentage;
        this.completedStepIds = completedStepIds;
        this.nextRecommendedStepId = nextRecommendedStepId;
    }

    public int getTotalSteps() {
        return totalSteps;
    }

    public int getCompletedSteps() {
        return completedSteps;
    }

    public int getInProgressSteps() {
        return inProgressSteps;
    }

    public int getRemainingSteps() {
        return remainingSteps;
    }

    public int getLockedSteps() {
        return lockedSteps;
    }

    public double getCompletionPercentage() {
        return completionPercentage;
    }

    public List<Long> getCompletedStepIds() {
        return completedStepIds;
    }

    public Long getNextRecommendedStepId() {
        return nextRecommendedStepId;
    }
}
