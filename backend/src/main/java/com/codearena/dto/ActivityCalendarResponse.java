package com.codearena.dto;

import java.time.LocalDate;
import java.util.List;

public class ActivityCalendarResponse {

    private final int year;
    private final long totalSubmissions;
    private final long acceptedSubmissions;
    private final int totalActiveDays;
    private final int currentStreak;
    private final int longestStreak;
    private final LocalDate lastActivityDate;
    private final List<Integer> availableYears;
    private final List<ActivityDayDto> days;

    public ActivityCalendarResponse(
            int year,
            long totalSubmissions,
            long acceptedSubmissions,
            int totalActiveDays,
            int currentStreak,
            int longestStreak,
            LocalDate lastActivityDate,
            List<Integer> availableYears,
            List<ActivityDayDto> days
    ) {
        this.year = year;
        this.totalSubmissions = totalSubmissions;
        this.acceptedSubmissions = acceptedSubmissions;
        this.totalActiveDays = totalActiveDays;
        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.lastActivityDate = lastActivityDate;
        this.availableYears = availableYears;
        this.days = days;
    }

    public int getYear() {
        return year;
    }

    public long getTotalSubmissions() {
        return totalSubmissions;
    }

    public long getAcceptedSubmissions() {
        return acceptedSubmissions;
    }

    public int getTotalActiveDays() {
        return totalActiveDays;
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public int getLongestStreak() {
        return longestStreak;
    }

    public LocalDate getLastActivityDate() {
        return lastActivityDate;
    }

    public List<Integer> getAvailableYears() {
        return availableYears;
    }

    public List<ActivityDayDto> getDays() {
        return days;
    }
}
