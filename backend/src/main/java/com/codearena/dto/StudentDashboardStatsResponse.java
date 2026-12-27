package com.codearena.dto;

import java.util.Collections;
import java.util.List;

/**
 * StudentDashboardStatsResponse
 *
 * Encapsulates all aggregated statistics for the authenticated student dashboard:
 * - Problems solved vs total available
 * - Submissions breakdown (total, accepted, wrong answer, other errors)
 * - Success rate (one-decimal precision)
 * - Current consecutive days learning streak
 * - Difficulty breakdown (easy, medium, hard)
 * - Topic-wise breakdown across all valid problem topics
 * - Deterministic list of weak topics requiring practice
 * - Recent submissions list (top 5)
 */
public class StudentDashboardStatsResponse {

    private long totalProblems;
    private long distinctProblemsSolved;
    private long totalSubmissions;
    private long acceptedSubmissions;
    private long wrongAnswerSubmissions;
    private long otherErrorSubmissions;
    private Double successRate;
    private int currentStreakDays;
    private DifficultyStatsDto difficulty;
    private List<RecentSubmissionDto> recentSubmissions;
    private List<TopicStatsDto> topicStats = Collections.emptyList();
    private List<String> weakTopics = Collections.emptyList();

    public StudentDashboardStatsResponse() {
    }

    public StudentDashboardStatsResponse(long totalProblems, long distinctProblemsSolved,
                                         long totalSubmissions, long acceptedSubmissions,
                                         long wrongAnswerSubmissions, long otherErrorSubmissions,
                                         Double successRate, int currentStreakDays,
                                         DifficultyStatsDto difficulty,
                                         List<RecentSubmissionDto> recentSubmissions) {
        this(totalProblems, distinctProblemsSolved, totalSubmissions, acceptedSubmissions,
                wrongAnswerSubmissions, otherErrorSubmissions, successRate, currentStreakDays,
                difficulty, recentSubmissions, Collections.emptyList(), Collections.emptyList());
    }

    public StudentDashboardStatsResponse(long totalProblems, long distinctProblemsSolved,
                                         long totalSubmissions, long acceptedSubmissions,
                                         long wrongAnswerSubmissions, long otherErrorSubmissions,
                                         Double successRate, int currentStreakDays,
                                         DifficultyStatsDto difficulty,
                                         List<RecentSubmissionDto> recentSubmissions,
                                         List<TopicStatsDto> topicStats,
                                         List<String> weakTopics) {
        this.totalProblems = totalProblems;
        this.distinctProblemsSolved = distinctProblemsSolved;
        this.totalSubmissions = totalSubmissions;
        this.acceptedSubmissions = acceptedSubmissions;
        this.wrongAnswerSubmissions = wrongAnswerSubmissions;
        this.otherErrorSubmissions = otherErrorSubmissions;
        this.successRate = successRate;
        this.currentStreakDays = currentStreakDays;
        this.difficulty = difficulty;
        this.recentSubmissions = recentSubmissions;
        this.topicStats = topicStats != null ? topicStats : Collections.emptyList();
        this.weakTopics = weakTopics != null ? weakTopics : Collections.emptyList();
    }

    public long getTotalProblems() {
        return totalProblems;
    }

    public void setTotalProblems(long totalProblems) {
        this.totalProblems = totalProblems;
    }

    public long getDistinctProblemsSolved() {
        return distinctProblemsSolved;
    }

    public void setDistinctProblemsSolved(long distinctProblemsSolved) {
        this.distinctProblemsSolved = distinctProblemsSolved;
    }

    public long getTotalSubmissions() {
        return totalSubmissions;
    }

    public void setTotalSubmissions(long totalSubmissions) {
        this.totalSubmissions = totalSubmissions;
    }

    public long getAcceptedSubmissions() {
        return acceptedSubmissions;
    }

    public void setAcceptedSubmissions(long acceptedSubmissions) {
        this.acceptedSubmissions = acceptedSubmissions;
    }

    public long getWrongAnswerSubmissions() {
        return wrongAnswerSubmissions;
    }

    public void setWrongAnswerSubmissions(long wrongAnswerSubmissions) {
        this.wrongAnswerSubmissions = wrongAnswerSubmissions;
    }

    public long getOtherErrorSubmissions() {
        return otherErrorSubmissions;
    }

    public void setOtherErrorSubmissions(long otherErrorSubmissions) {
        this.otherErrorSubmissions = otherErrorSubmissions;
    }

    public Double getSuccessRate() {
        return successRate;
    }

    public void setSuccessRate(Double successRate) {
        this.successRate = successRate;
    }

    public int getCurrentStreakDays() {
        return currentStreakDays;
    }

    public void setCurrentStreakDays(int currentStreakDays) {
        this.currentStreakDays = currentStreakDays;
    }

    public DifficultyStatsDto getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(DifficultyStatsDto difficulty) {
        this.difficulty = difficulty;
    }

    public List<RecentSubmissionDto> getRecentSubmissions() {
        return recentSubmissions;
    }

    public void setRecentSubmissions(List<RecentSubmissionDto> recentSubmissions) {
        this.recentSubmissions = recentSubmissions;
    }

    public List<TopicStatsDto> getTopicStats() {
        return topicStats;
    }

    public void setTopicStats(List<TopicStatsDto> topicStats) {
        this.topicStats = topicStats != null ? topicStats : Collections.emptyList();
    }

    public List<String> getWeakTopics() {
        return weakTopics;
    }

    public void setWeakTopics(List<String> weakTopics) {
        this.weakTopics = weakTopics != null ? weakTopics : Collections.emptyList();
    }
}
