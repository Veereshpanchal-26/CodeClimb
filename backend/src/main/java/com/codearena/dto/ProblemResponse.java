package com.codearena.dto;

import com.codearena.entity.Problem;
import java.time.LocalDateTime;

public class ProblemResponse {

    private Long id;
    private String title;
    private String description;
    private String difficulty;
    private String topic;
    private String inputDescription;
    private String outputDescription;
    private String sampleInput;
    private String sampleOutput;
    private String constraints;
    private LocalDateTime createdAt;

    public ProblemResponse() {
    }

    private ProblemResponse(
            Long id,
            String title,
            String description,
            String difficulty,
            String topic,
            String inputDescription,
            String outputDescription,
            String sampleInput,
            String sampleOutput,
            String constraints,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.difficulty = difficulty;
        this.topic = topic;
        this.inputDescription = inputDescription;
        this.outputDescription = outputDescription;
        this.sampleInput = sampleInput;
        this.sampleOutput = sampleOutput;
        this.constraints = constraints;
        this.createdAt = createdAt;
    }

    public static ProblemResponse fromEntity(Problem problem) {
        String topic = (problem.getTopic() != null && !problem.getTopic().isBlank())
                ? problem.getTopic()
                : Problem.DEFAULT_TOPIC;
        return new ProblemResponse(
                problem.getId(),
                problem.getTitle(),
                problem.getDescription(),
                problem.getDifficulty().getDisplayName(),
                topic,
                problem.getInputDescription(),
                problem.getOutputDescription(),
                problem.getSampleInput(),
                problem.getSampleOutput(),
                problem.getConstraints(),
                problem.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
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

    public String getInputDescription() {
        return inputDescription;
    }

    public String getOutputDescription() {
        return outputDescription;
    }

    public String getSampleInput() {
        return sampleInput;
    }

    public String getSampleOutput() {
        return sampleOutput;
    }

    public String getConstraints() {
        return constraints;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
