package com.codearena.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "problems")
public class Problem {

    public static final String DEFAULT_TOPIC = "Fundamentals";

    public static final List<String> ALLOWED_TOPICS = List.of(
            "Fundamentals",
            "Mathematics",
            "Arrays",
            "Strings",
            "Hashing",
            "Searching",
            "Sorting",
            "Stacks & Queues",
            "Recursion",
            "Dynamic Programming",
            "Graphs",
            "Matrices"
    );

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ProblemDifficulty difficulty;

    @Column(nullable = false, length = 50)
    private String topic = DEFAULT_TOPIC;

    @Column(name = "input_description", nullable = false, columnDefinition = "LONGTEXT")
    private String inputDescription;

    @Column(name = "output_description", nullable = false, columnDefinition = "LONGTEXT")
    private String outputDescription;

    @Column(name = "sample_input", nullable = false, columnDefinition = "LONGTEXT")
    private String sampleInput;

    @Column(name = "sample_output", nullable = false, columnDefinition = "LONGTEXT")
    private String sampleOutput;

    @Column(name = "problem_constraints", nullable = false, columnDefinition = "LONGTEXT")
    private String constraints;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Problem() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (topic == null || topic.isBlank()) {
            topic = DEFAULT_TOPIC;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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
        this.topic = topic;
    }

    public String getInputDescription() {
        return inputDescription;
    }

    public void setInputDescription(String inputDescription) {
        this.inputDescription = inputDescription;
    }

    public String getOutputDescription() {
        return outputDescription;
    }

    public void setOutputDescription(String outputDescription) {
        this.outputDescription = outputDescription;
    }

    public String getSampleInput() {
        return sampleInput;
    }

    public void setSampleInput(String sampleInput) {
        this.sampleInput = sampleInput;
    }

    public String getSampleOutput() {
        return sampleOutput;
    }

    public void setSampleOutput(String sampleOutput) {
        this.sampleOutput = sampleOutput;
    }

    public String getConstraints() {
        return constraints;
    }

    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
