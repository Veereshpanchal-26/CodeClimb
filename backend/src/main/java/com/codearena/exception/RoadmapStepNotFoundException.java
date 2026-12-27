package com.codearena.exception;

public class RoadmapStepNotFoundException extends RuntimeException {

    public RoadmapStepNotFoundException(Long stepId) {
        super("Roadmap step with ID " + stepId + " was not found.");
    }
}
