package com.codearena.dto;

import java.util.List;

public class RoadmapResponse {

    private final RoadmapProgressSummaryResponse summary;
    private final List<RoadmapStageResponse> stages;

    public RoadmapResponse(RoadmapProgressSummaryResponse summary, List<RoadmapStageResponse> stages) {
        this.summary = summary;
        this.stages = stages;
    }

    public RoadmapProgressSummaryResponse getSummary() {
        return summary;
    }

    public List<RoadmapStageResponse> getStages() {
        return stages;
    }
}
