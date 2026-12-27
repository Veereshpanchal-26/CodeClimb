package com.codearena.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "contest_problems",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_contest_problems_contest_problem", columnNames = {"contest_id", "problem_id"}),
                @UniqueConstraint(name = "uk_contest_problems_contest_order", columnNames = {"contest_id", "sort_order"})
        }
)
public class ContestProblem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contest_id", nullable = false)
    private Long contestId;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "sort_order", nullable = false, columnDefinition = "INT UNSIGNED")
    private Integer sortOrder = 1;

    @Column(nullable = false, columnDefinition = "INT UNSIGNED")
    private Integer points = 100;

    public ContestProblem() {
    }

    public ContestProblem(Long contestId, Long problemId, Integer sortOrder, Integer points) {
        this.contestId = contestId;
        this.problemId = problemId;
        this.sortOrder = sortOrder;
        this.points = points;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getContestId() {
        return contestId;
    }

    public void setContestId(Long contestId) {
        this.contestId = contestId;
    }

    public Long getProblemId() {
        return problemId;
    }

    public void setProblemId(Long problemId) {
        this.problemId = problemId;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }
}
