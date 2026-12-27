package com.codearena.dto;

import java.util.List;

public class RoadmapStageResponse {

    private final int stageOrder;
    private final String title;
    private final int completedCount;
    private final int totalCount;
    private final List<RoadmapStepResponse> steps;

    public RoadmapStageResponse(
            int stageOrder,
            String title,
            int completedCount,
            int totalCount,
            List<RoadmapStepResponse> steps
    ) {
        this.stageOrder = stageOrder;
        this.title = title;
        this.completedCount = completedCount;
        this.totalCount = totalCount;
        this.steps = steps;
    }

    public int getStageOrder() {
        return stageOrder;
    }

    public String getTitle() {
        return title;
    }

    public int getCompletedCount() {
        return completedCount;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public List<RoadmapStepResponse> getSteps() {
        return steps;
    }
}
