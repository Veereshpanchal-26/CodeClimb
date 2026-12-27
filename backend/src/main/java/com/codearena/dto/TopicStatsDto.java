package com.codearena.dto;

/**
 * TopicStatsDto
 *
 * Represents topic-wise performance analytics for the authenticated student:
 * - Problem catalog coverage (total available, distinct attempted, distinct solved)
 * - Submission breakdown (total, accepted, wrong answer, other completed errors)
 * - Acceptance rate across completed submissions (one-decimal precision)
 * - Deterministic weakness indicator and strength level
 *
 * Strength levels:
 * - NOT_ATTEMPTED: zero attempted problems in this topic (never classified as weak)
 * - INSUFFICIENT_DATA: attempted, but fewer than 3 completed submissions (not classified as weak)
 * - WEAK: at least 3 completed submissions AND (acceptanceRate < 50.0% OR (attempted >= 2 AND solved == 0))
 * - DEVELOPING: at least 3 completed submissions, not weak, and acceptanceRate < 75.0%
 * - STRONG: at least 3 completed submissions and acceptanceRate >= 75.0%
 */
public class TopicStatsDto {

    private String topic;
    private long totalProblems;
    private long distinctAttemptedProblems;
    private long distinctSolvedProblems;
    private long totalSubmissions;
    private long acceptedSubmissions;
    private long wrongAnswerSubmissions;
    private long otherErrorSubmissions;
    private double acceptanceRate;
    private boolean weak;
    private String strengthLevel;

    public TopicStatsDto() {
    }

    public TopicStatsDto(
            String topic,
            long totalProblems,
            long distinctAttemptedProblems,
            long distinctSolvedProblems,
            long totalSubmissions,
            long acceptedSubmissions,
            long wrongAnswerSubmissions,
            long otherErrorSubmissions,
            double acceptanceRate,
            boolean weak,
            String strengthLevel
    ) {
        this.topic = topic;
        this.totalProblems = totalProblems;
        this.distinctAttemptedProblems = distinctAttemptedProblems;
        this.distinctSolvedProblems = distinctSolvedProblems;
        this.totalSubmissions = totalSubmissions;
        this.acceptedSubmissions = acceptedSubmissions;
        this.wrongAnswerSubmissions = wrongAnswerSubmissions;
        this.otherErrorSubmissions = otherErrorSubmissions;
        this.acceptanceRate = acceptanceRate;
        this.weak = weak;
        this.strengthLevel = strengthLevel;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public long getTotalProblems() {
        return totalProblems;
    }

    public void setTotalProblems(long totalProblems) {
        this.totalProblems = totalProblems;
    }

    public long getDistinctAttemptedProblems() {
        return distinctAttemptedProblems;
    }

    public void setDistinctAttemptedProblems(long distinctAttemptedProblems) {
        this.distinctAttemptedProblems = distinctAttemptedProblems;
    }

    public long getDistinctSolvedProblems() {
        return distinctSolvedProblems;
    }

    public void setDistinctSolvedProblems(long distinctSolvedProblems) {
        this.distinctSolvedProblems = distinctSolvedProblems;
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

    public double getAcceptanceRate() {
        return acceptanceRate;
    }

    public void setAcceptanceRate(double acceptanceRate) {
        this.acceptanceRate = acceptanceRate;
    }

    public boolean isWeak() {
        return weak;
    }

    public void setWeak(boolean weak) {
        this.weak = weak;
    }

    public String getStrengthLevel() {
        return strengthLevel;
    }

    public void setStrengthLevel(String strengthLevel) {
        this.strengthLevel = strengthLevel;
    }
}
