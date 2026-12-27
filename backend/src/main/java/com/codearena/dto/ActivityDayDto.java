package com.codearena.dto;

import java.time.LocalDate;

public class ActivityDayDto {

    private final LocalDate date;
    private final long totalSubmissions;
    private final long acceptedSubmissions;
    private final boolean active;
    private final int activityLevel;

    public ActivityDayDto(
            LocalDate date,
            long totalSubmissions,
            long acceptedSubmissions,
            boolean active,
            int activityLevel
    ) {
        this.date = date;
        this.totalSubmissions = totalSubmissions;
        this.acceptedSubmissions = acceptedSubmissions;
        this.active = active;
        this.activityLevel = activityLevel;
    }

    public LocalDate getDate() {
        return date;
    }

    public long getTotalSubmissions() {
        return totalSubmissions;
    }

    public long getAcceptedSubmissions() {
        return acceptedSubmissions;
    }

    public boolean isActive() {
        return active;
    }

    public int getActivityLevel() {
        return activityLevel;
    }
}
