package com.codearena.dto;

import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * ProblemRequest DTO
 * 
 * Encapsulates the payload for creating and updating coding problems in CodeClimb.
 * Enforces validation rules matching the database schema and domain requirements:
 * - Title is required, trimmed, and capped at 200 characters.
 * - Difficulty must not be null and accepts EASY, MEDIUM, or HARD.
 * - Descriptions, sample I/O, and constraints must not be blank.
 * - No internal persistence fields (id, timestamps) are exposed.
 */
public class ProblemRequest {

    @NotBlank(message = "Title is required.")
    @Size(max = 200, message = "Title must not exceed 200 characters.")
    private String title;

    @NotNull(message = "Difficulty is required (EASY, MEDIUM, or HARD).")
    @JsonFormat(with = JsonFormat.Feature.ACCEPT_CASE_INSENSITIVE_VALUES)
    private ProblemDifficulty difficulty;

    @NotBlank(message = "Topic is required.")
    @Size(max = 50, message = "Topic must not exceed 50 characters.")
    private String topic;

    @NotBlank(message = "Description is required.")
    private String description;

    @NotBlank(message = "Input description is required.")
    private String inputDescription;

    @NotBlank(message = "Output description is required.")
    private String outputDescription;

    @NotBlank(message = "Sample input is required.")
    private String sampleInput;

    @NotBlank(message = "Sample output is required.")
    private String sampleOutput;

    @NotBlank(message = "Constraints are required.")
    private String constraints;

    public ProblemRequest() {
    }

    public ProblemRequest(
            String title,
            ProblemDifficulty difficulty,
            String description,
            String inputDescription,
            String outputDescription,
            String sampleInput,
            String sampleOutput,
            String constraints
    ) {
        this(
                title,
                difficulty,
                Problem.DEFAULT_TOPIC,
                description,
                inputDescription,
                outputDescription,
                sampleInput,
                sampleOutput,
                constraints
        );
    }

    public ProblemRequest(
            String title,
            ProblemDifficulty difficulty,
            String topic,
            String description,
            String inputDescription,
            String outputDescription,
            String sampleInput,
            String sampleOutput,
            String constraints
    ) {
        setTitle(title);
        setDifficulty(difficulty);
        setTopic(topic);
        setDescription(description);
        setInputDescription(inputDescription);
        setOutputDescription(outputDescription);
        setSampleInput(sampleInput);
        setSampleOutput(sampleOutput);
        setConstraints(constraints);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = (title != null) ? title.trim() : null;
    }

    public ProblemDifficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(ProblemDifficulty difficulty) {
        this.difficulty = difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = (topic != null) ? topic.trim() : null;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = (description != null) ? description.trim() : null;
    }

    public String getInputDescription() {
        return inputDescription;
    }

    public void setInputDescription(String inputDescription) {
        this.inputDescription = (inputDescription != null) ? inputDescription.trim() : null;
    }

    public String getOutputDescription() {
        return outputDescription;
    }

    public void setOutputDescription(String outputDescription) {
        this.outputDescription = (outputDescription != null) ? outputDescription.trim() : null;
    }

    public String getSampleInput() {
        return sampleInput;
    }

    public void setSampleInput(String sampleInput) {
        this.sampleInput = (sampleInput != null) ? sampleInput.trim() : null;
    }

    public String getSampleOutput() {
        return sampleOutput;
    }

    public void setSampleOutput(String sampleOutput) {
        this.sampleOutput = (sampleOutput != null) ? sampleOutput.trim() : null;
    }

    public String getConstraints() {
        return constraints;
    }

    public void setConstraints(String constraints) {
        this.constraints = (constraints != null) ? constraints.trim() : null;
    }
}

